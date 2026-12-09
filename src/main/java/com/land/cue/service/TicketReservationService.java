package com.land.cue.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.entity.EventSession;
import com.land.cue.entity.Ticket;
import com.land.cue.entity.TicketOrder;
import com.land.cue.mapper.*;
import com.land.cue.utils.OrderStatusConstants;
import com.land.cue.utils.RedisConstants;
import com.land.cue.utils.ReservationStatusConstants;
import com.land.cue.utils.TicketStatusConstants;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Redis 购票资源：Lua 负责预占和释放，订单是否落库由数据库判断。
 * 与演出展示缓存分开，库存和购票资格不设置随机 TTL。
 */
@Slf4j
@Service
public class TicketReservationService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private EventSessionMapper eventSessionMapper;

    @Resource
    private TicketOrderMapper ticketOrderMapper;

    @Resource
    private TicketMapper ticketMapper;

    @Resource
    private SessionBuyerQuotaMapper buyerQuotaMapper;

    @Resource
    private SessionHolderClaimMapper holderClaimMapper;

    // Lua 脚本配置：和 HMDP 一样，在静态代码块中加载，后续请求重复使用
    private static final DefaultRedisScript<Long> RESERVE_SCRIPT;
    private static final DefaultRedisScript<Long> RELEASE_SCRIPT;

    static {
        RESERVE_SCRIPT = new DefaultRedisScript<>();
        RESERVE_SCRIPT.setLocation(new ClassPathResource("lua/ticket-reserve.lua"));
        RESERVE_SCRIPT.setResultType(Long.class);

        RELEASE_SCRIPT = new DefaultRedisScript<>();
        RELEASE_SCRIPT.setLocation(new ClassPathResource("lua/ticket-release.lua"));
        RELEASE_SCRIPT.setResultType(Long.class);
    }

    /**
     * 手动预热场次库存，已有库存时不覆盖正在使用的数据。
     * 从数据库恢复历史订单的额度、持票人和预占记录，不能把已购数量清零。
     * 初始化/重建期间应暂停该场次购票；普通请求不自动重建库存。
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void initializeSession(Long sessionId) {
        // 1. 查询并锁定场次，初始化期间应暂停该场次购票
        EventSession session = eventSessionMapper.selectForUpdate(sessionId);
        if (session == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "场次不存在");
        }
        // 2. 已有库存就直接返回，避免重复预热把预占库存覆盖回去
        String stockKey = RedisConstants.TICKET_STOCK_KEY + sessionId;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(stockKey))) {
            return;
        }

        // 3. 查询仍占用资源的订单和门票，不能把已购数量当成零
        QueryWrapper<TicketOrder> orderQuery = new QueryWrapper<TicketOrder>()
                .eq("session_id", sessionId)
                .in("status", OrderStatusConstants.PENDING_PAYMENT, OrderStatusConstants.PAID);
        List<TicketOrder> orders = ticketOrderMapper.selectList(orderQuery);

        QueryWrapper<Ticket> ticketQuery = new QueryWrapper<Ticket>()
                .eq("session_id", sessionId)
                .in("status", TicketStatusConstants.PENDING_PAYMENT,
                        TicketStatusConstants.VALID, TicketStatusConstants.CHECKED_IN);
        List<Ticket> tickets = ticketMapper.selectList(ticketQuery);

        // 4. 根据历史订单恢复数据库额度和持票资格，唯一约束会阻止重复占用
        buyerQuotaMapper.clearSession(sessionId);
        buyerQuotaMapper.rebuildSession(sessionId);
        holderClaimMapper.clearSession(sessionId);
        holderClaimMapper.rebuildSession(sessionId);

        // 5. 按订单归集持票人，后面逐个订单恢复 Redis 预占记录
        Map<Long, List<String>> orderHolders = new HashMap<>();
        for (Ticket ticket : tickets) {
            List<String> holderIds = orderHolders.get(ticket.getOrderId());
            if (holderIds == null) {
                holderIds = new ArrayList<>();
                orderHolders.put(ticket.getOrderId(), holderIds);
            }
            holderIds.add(ticket.getHolderUserId().toString());
        }

        // 6. 有历史订单才恢复买家和持票记录；新场次的 Hash 由下单 Lua 自动创建
        String buyerKey = RedisConstants.TICKET_BUYER_KEY + sessionId;
        String holderKey = RedisConstants.TICKET_HOLDER_KEY + sessionId;
        Map<String, String> buyers = new LinkedHashMap<>();
        Map<String, String> holders = new LinkedHashMap<>();
        for (TicketOrder order : orders) {
            String buyerId = order.getBuyerUserId().toString();
            int bought = Integer.parseInt(buyers.getOrDefault(buyerId, "0"));
            buyers.put(buyerId, String.valueOf(bought + order.getQuantity()));

            List<String> holderIds = new ArrayList<>(
                    orderHolders.getOrDefault(order.getId(), Collections.emptyList())
            );
            Collections.sort(holderIds);
            if (holderIds.size() != order.getQuantity()) {
                throw new BusinessException(ErrorCode.CONFLICT, "历史订单与有效门票数量不一致，请先核对");
            }
            for (String holderId : holderIds) {
                if (holders.containsKey(holderId)) {
                    throw new BusinessException(ErrorCode.CONFLICT, "历史持票人存在重复购票，请先核对");
                }
                holders.put(holderId, order.getOrderNo());
            }
            saveExistingReservation(order, holderIds);
        }

        // 7. 恢复历史购票数据；没有历史订单时不创建空 Hash
        stringRedisTemplate.delete(List.of(buyerKey, holderKey));
        if (!buyers.isEmpty()) {
            stringRedisTemplate.opsForHash().putAll(buyerKey, buyers);
        }
        if (!holders.isEmpty()) {
            stringRedisTemplate.opsForHash().putAll(holderKey, holders);
        }

        // 8. 数据库提交后最后写库存，Lua 查到库存后才允许购买
        // 使用数据库当前可售数，不能用总票数覆盖已经售出的部分
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                stringRedisTemplate.opsForValue().set(stockKey, session.getAvailableStock().toString());
            }
        });
    }

    /**
     * 执行购票 Lua，原子占用库存、买家累计额度和持票资格。
     * @return 0 成功；1 未初始化；2 库存不足；3 数量错误；4 超限；5 持票人重复；6 处理中；7 幂等冲突
     */
    public int reserve(TicketOrder order, List<Long> holderIds, int purchaseLimit) {
        // 1. 准备脚本需要的 Key，顺序对应 Lua 中的 KEYS[1]～KEYS[5]
        Long sessionId = order.getSessionId();
        List<String> keys = List.of(
                RedisConstants.TICKET_STOCK_KEY + sessionId,  // 库存
                RedisConstants.TICKET_BUYER_KEY + sessionId,  // 买家累计张数
                RedisConstants.TICKET_HOLDER_KEY + sessionId, // 持票资格
                requestKey(order),                          // 本次请求记录
                reservationKey(order.getOrderNo())           // 本订单预占记录
        );

        // 2. 持票人 ID 转成字符串，再序列化为 JSON，避免 Lua 数字精度丢失
        List<String> holderStrings = new ArrayList<>();
        for (Long holderId : holderIds) {
            holderStrings.add(holderId.toString());
        }

        // 3. 执行脚本，后面的参数依次对应 ARGV[1]～ARGV[6]
        Long result = stringRedisTemplate.execute(
                RESERVE_SCRIPT,
                keys,
                order.getBuyerUserId().toString(), // 买家 ID
                order.getQuantity().toString(),    // 购买数量
                String.valueOf(purchaseLimit),     // 场次限购数
                order.getRequestHash(),            // 请求内容摘要
                order.getOrderNo(),                // 订单号
                JSONUtil.toJsonStr(holderStrings)  // 持票人 ID 列表
        );

        // 4. 返回脚本结果，业务提示由订单 Service 判断
        if (result == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "库存预占结果未知，请使用相同请求标识重试");
        }
        return result.intValue();
    }

    /** 查询 Redis 中已有请求对应的订单号；命中后无需再查数据库。 */
    public String findRequestOrderNo(Long buyerId, String keyHash, String requestHash) {
        Map<Object, Object> request = stringRedisTemplate.opsForHash().entries(
                requestKey(buyerId, keyHash));
        if (request.isEmpty()) {
            return null;
        }
        if (!requestHash.equals(request.get("requestHash"))) {
            throw new BusinessException(ErrorCode.CONFLICT, "相同 Idempotency-Key 不能用于不同下单内容");
        }
        if (ReservationStatusConstants.RELEASED.equals(request.get("state"))) {
            return null; // 上次创建失败且已经归还资源，允许重新尝试。
        }
        Object orderNo = request.get("orderNo");
        return orderNo == null ? null : orderNo.toString();
    }

    /** 数据库命中幂等订单后回填 Redis，避免后续重试重复查询数据库。 */
    public void cacheRequestOrderNo(Long buyerId, String keyHash, String requestHash, String orderNo) {
        stringRedisTemplate.opsForHash().putAll(requestKey(buyerId, keyHash), Map.of(
                "requestHash", requestHash,
                "orderNo", orderNo,
                "state", ReservationStatusConstants.RESERVED
        ));
    }

    /** 落库之前确认资源仍在占用，已释放的迟到任务直接跳过。 */
    public boolean isReserved(String orderNo) {
        return ReservationStatusConstants.RESERVED.equals(
                stringRedisTemplate.opsForHash().get(reservationKey(orderNo), "state"));
    }

    /**
     * 按订单释放全部资源。脚本记录释放状态，重复执行或迟到的旧回调不会重复返还。
     * 返回 true 表示本次释放成功或此前已经释放；false 需要人工核对/后续补偿。
     */
    public boolean release(TicketOrder order, String releasedState) {
        // 1. 只有创建回滚或订单取消才允许释放
        if (!ReservationStatusConstants.RELEASED.equals(releasedState)
                && !ReservationStatusConstants.CANCELLED.equals(releasedState)) {
            throw new IllegalArgumentException("释放状态不合法");
        }

        // 2. 准备库存、额度、持票资格和记录的 Key
        Long sessionId = order.getSessionId();
        List<String> keys = List.of(
                RedisConstants.TICKET_STOCK_KEY + sessionId,
                RedisConstants.TICKET_BUYER_KEY + sessionId,
                RedisConstants.TICKET_HOLDER_KEY + sessionId,
                reservationKey(order.getOrderNo()),
                requestKey(order)
        );
        try {
            // 3. 通过 Lua 一次归还全部资源，重复释放会直接返回，不再增加库存
            Long result = stringRedisTemplate.execute(
                    RELEASE_SCRIPT, keys, order.getOrderNo(), releasedState
            );
            if (Long.valueOf(0).equals(result) || Long.valueOf(1).equals(result)) {
                return true;
            }
            log.error("购票资源释放未成功，orderNo={}，result={}", order.getOrderNo(), result);
        } catch (Exception e) {
            log.error("购票资源释放异常，orderNo={}", order.getOrderNo(), e);
        }
        return false;
    }

    /** 每笔订单一个预占记录，释放时据此确认资源归属。 */
    public static String reservationKey(String orderNo) {
        return RedisConstants.TICKET_RESERVATION_KEY + orderNo;
    }

    private static String requestKey(TicketOrder order) {
        // 历史订单可能没有幂等键，仍然可以按订单号初始化并取消。
        String key = order.getIdempotencyKey();
        if (key == null) {
            key = "legacy:" + order.getOrderNo();
        }
        return requestKey(order.getBuyerUserId(), key);
    }

    private static String requestKey(Long buyerId, String keyHash) {
        return RedisConstants.TICKET_REQUEST_KEY + buyerId + ":" + keyHash;
    }

    /** 初始化时，给已有订单补齐 Redis 预占记录，之后才能按订单安全取消。 */
    private void saveExistingReservation(TicketOrder order, List<String> holders) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("state", ReservationStatusConstants.RESERVED);
        data.put("buyerId", order.getBuyerUserId().toString());
        data.put("quantity", order.getQuantity().toString());
        data.put("holders", JSONUtil.toJsonStr(holders));
        data.put("orderNo", order.getOrderNo());
        stringRedisTemplate.opsForHash().putAll(reservationKey(order.getOrderNo()), data);
        if (order.getIdempotencyKey() != null && order.getRequestHash() != null) {
            stringRedisTemplate.opsForHash().putAll(requestKey(order), Map.of(
                    "requestHash", order.getRequestHash(), "orderNo", order.getOrderNo(),
                    "state", ReservationStatusConstants.RESERVED));
        }
    }
}
