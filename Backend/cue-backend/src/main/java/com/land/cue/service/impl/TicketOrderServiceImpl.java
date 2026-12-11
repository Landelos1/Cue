package com.land.cue.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.CreateOrderDTO;
import com.land.cue.dto.Result;
import com.land.cue.dto.TicketOrderDTO;
import com.land.cue.dto.TicketOrderMessage;
import com.land.cue.entity.*;
import com.land.cue.mapper.*;
import com.land.cue.producer.TicketOrderProducer;
import com.land.cue.service.TicketOrderService;
import com.land.cue.service.TicketReservationService;
import com.land.cue.utils.EventStatusConstants;
import com.land.cue.utils.OrderStatusConstants;
import com.land.cue.utils.ReservationStatusConstants;
import com.land.cue.utils.TicketStatusConstants;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

/**
 * 订单业务：校验购票资格、Redis 预占、数据库落单、支付、取消和超时关闭。
 * 单表操作使用 MyBatis-Plus；事务内写入失败时抛出异常，让数据库回滚。
 */
@Slf4j
@Service
public class TicketOrderServiceImpl extends ServiceImpl<TicketOrderMapper, TicketOrder>
        implements TicketOrderService {

    @Resource
    private EventSessionMapper eventSessionMapper;

    @Resource
    private EventMapper eventMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private TicketMapper ticketMapper;

    @Resource
    private SessionBuyerQuotaMapper buyerQuotaMapper;

    @Resource
    private SessionHolderClaimMapper holderClaimMapper;

    @Resource
    private TicketReservationService reservationService;

    @Resource
    private TicketOrderProducer ticketOrderProducer;

    //region 旧版本：本地线程池配置（已切换 Kafka，保留供参考）
    // 需要恢复时，重新导入 Lazy、ThreadPoolTaskExecutor、PostConstruct 和 PreDestroy。
    // @Resource
    // @Lazy
    // private TicketOrderService proxy; // 通过代理调用 saveOrder，使事务生效
    //
    // private final ThreadPoolTaskExecutor orderExecutor = new ThreadPoolTaskExecutor();
    //
    // @PostConstruct
    // public void init() {
    //     orderExecutor.setCorePoolSize(1);
    //     orderExecutor.setMaxPoolSize(1);
    //     orderExecutor.setQueueCapacity(1024);
    //     orderExecutor.setThreadNamePrefix("cue-order-");
    //     orderExecutor.setWaitForTasksToCompleteOnShutdown(true);
    //     orderExecutor.setAwaitTerminationSeconds(30);
    //     orderExecutor.initialize();
    // }
    //
    // @PreDestroy
    // public void destroy() {
    //     orderExecutor.shutdown();
    // }
    //endregion

    /**
     * 受理购票请求；相同买家、幂等键和请求内容返回同一个订单号。
     * 创建接口只返回订单号，详情仍通过独立 GET 接口查询。
     *
     * @param buyerUserId Controller 从登录态中取得的买家 ID
     * @param idempotencyKey 本次购买的请求标识，网络重试时保持不变
     * @param request 场次 ID 和持票人 ID 列表
     * @return 订单号
     */
    @Override
    public Result<String> createOrder(Long buyerUserId, String idempotencyKey, CreateOrderDTO request) {
        // 1. 校验登录用户、幂等键和请求参数
        checkCreateRequest(buyerUserId, idempotencyKey, request);

        // 持票人排序后计算请求摘要，同一组人换个填写顺序仍是同一次请求
        Long sessionId = request.getSessionId();
        List<Long> holderUserIds = new ArrayList<>(request.getHolderUserIds());
        Collections.sort(holderUserIds);
        int quantity = holderUserIds.size();

        // 2. 优先用 Redis 处理幂等重试，未命中再查询数据库
        // Key 存摘要，避免数据库不区分大小写；持票人排序后再计算请求摘要
        String keyHash = DigestUtil.sha256Hex(idempotencyKey);
        String requestHash = DigestUtil.sha256Hex(sessionId + ":" + CollUtil.join(holderUserIds, ","));
        // 先查 Redis 幂等记录，重复请求命中后直接返回，不再查询数据库。
        String cachedOrderNo = reservationService.findRequestOrderNo(buyerUserId, keyHash, requestHash);
        if (cachedOrderNo != null) {
            return Result.ok(cachedOrderNo);
        }

        // Redis 未命中时查询数据库，兼容缓存丢失或历史订单。
        TicketOrder existing = findIdempotentOrder(buyerUserId, keyHash, requestHash);
        if (existing != null) {
            // 数据库命中后回填 Redis，后续相同请求可以直接返回。
            reservationService.cacheRequestOrderNo(buyerUserId, keyHash, requestHash, existing.getOrderNo());
            return Result.ok(existing.getOrderNo());
        }

        // 3. 校验场次、售票时间和持票人
        EventSession session = eventSessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "场次不存在");
        }
        Event event = eventMapper.selectById(session.getEventId());
        if (event == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "演出不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        checkSaleTime(session, event, now);

        List<User> holders = userMapper.selectByIds(holderUserIds);
        if (holders.size() != quantity) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "存在未注册的持票人");
        }
        if (quantity > session.getPurchaseLimit()) {
            throw new BusinessException(ErrorCode.CONFLICT, "超过该场次买家累计限购数量");
        }

        // 4. 生成订单号并组装订单，暂时还没有写入数据库
        TicketOrder order = TicketOrder.builder()
                .orderNo("CUE" + UUID.randomUUID().toString().replace("-", ""))
                .buyerUserId(buyerUserId)
                .sessionId(sessionId)
                .quantity(quantity)
                .unitPrice(session.getTicketPrice())
                .totalAmount(session.getTicketPrice() * quantity)
                .status(OrderStatusConstants.PENDING_PAYMENT)
                .idempotencyKey(keyHash)
                .requestHash(requestHash)
                .payDeadline(now.plusMinutes(15))
                .createdAt(now)
                .updatedAt(now)
                .build();

        // 5. 执行 Lua，检查资格并预占库存、买家额度和持票资格
        int result = reservationService.reserve(order, holderUserIds, session.getPurchaseLimit());
        if (result == 6) {
            // 并发请求都可能通过第 2 步；Lua 只允许其中一个预占，其他请求取原订单号。
            cachedOrderNo = reservationService.findRequestOrderNo(buyerUserId, keyHash, requestHash);
            if (cachedOrderNo != null) {
                return Result.ok(cachedOrderNo);
            }
            throw new BusinessException(ErrorCode.CONFLICT, "下单请求正在处理，请使用相同 Idempotency-Key 重试");
        }
        checkReservationResult(result);

        //region 旧版本：投递本地队列（已切换 Kafka，保留供参考）
/*        // 6. 投递本地队列，后台线程执行 saveOrder。
        try {
            orderExecutor.execute(() -> handleOrder(order, holderUserIds, session.getPurchaseLimit()));
        } catch (RejectedExecutionException e) {
            // 队列满或正在关闭，任务确定未被接受，可以立即归还资源。
            reservationService.release(order, ReservationStatusConstants.RELEASED);
            throw new BusinessException(ErrorCode.CONFLICT, "下单队列繁忙，请使用相同请求标识重试");
        }*/
        //endregion
        // 6. 组装订单消息，发送给 Kafka
        TicketOrderMessage message = new TicketOrderMessage(
                order,
                holderUserIds,
                session.getPurchaseLimit()
        );

        try {
            // 等待 Kafka 确认消息发送结果
            ticketOrderProducer.sendOrder(message).get();
        } catch (InterruptedException e) {
            // 当前线程被中断时，恢复中断标记
            Thread.currentThread().interrupt();

            log.error("订单消息发送结果未确认，orderNo={}", order.getOrderNo(), e);
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "订单消息发送结果未确认，请记录订单号并核对：" + order.getOrderNo()
            );
        } catch (ExecutionException e) {
            log.error("订单消息发送失败或结果未确认，orderNo={}", order.getOrderNo(), e);
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "订单消息发送失败或结果未确认，请记录订单号并核对：" + order.getOrderNo()
            );
        }

        // 7. 返回订单号，消费者收到消息后异步创建订单
        return Result.ok(order.getOrderNo());
    }

    //region 旧版本：本地队列处理订单（已切换 Kafka，保留供参考）
    // private void handleOrder(TicketOrder order, List<Long> holderUserIds, int purchaseLimit) {
    //     try {
    //         proxy.saveOrder(order, holderUserIds, purchaseLimit);
    //     } catch (Exception e) {
    //         log.error("异步下单失败，orderNo={}", order.getOrderNo(), e);
    //     }
    // }
    //endregion

    /** 校验基础参数，不操作数据库和 Redis。 */
    private void checkCreateRequest(Long buyerUserId, String idempotencyKey, CreateOrderDTO request) {
        // 1. 买家 ID 必须来自登录态
        if (buyerUserId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        // 2. 幂等键用于标识同一次购买，失败重试时不能更换
        if (idempotencyKey == null || !idempotencyKey.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new BusinessException(
                    ErrorCode.INVALID_REQUEST, "Idempotency-Key 必须为 1～64 位字母、数字、下划线或横线"
            );
        }

        // 3. 场次必须有效，一次购买 1～3 张票
        if (request == null || request.getSessionId() == null || request.getSessionId() <= 0
                || request.getHolderUserIds() == null || request.getHolderUserIds().isEmpty()
                || request.getHolderUserIds().size() > 3) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "场次和持票人不合法，一次最多购买 3 张");
        }

        // 4. 每个持票人 ID 必须有效，同一订单不能重复填写同一个人
        List<Long> holderUserIds = request.getHolderUserIds();
        HashSet<Long> holders = new HashSet<>();
        for (Long holderUserId : holderUserIds) {
            if (holderUserId == null || holderUserId <= 0) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "场次和持票人不合法，一次最多购买 3 张");
            }
            if (!holders.add(holderUserId)) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "持票人不能重复");
            }
        }
    }

    /** 检查演出状态和售票时间，开始演出后不能再购票。 */
    private void checkSaleTime(EventSession session, Event event, LocalDateTime now) {
        // 1. 演出和场次都必须处于可售状态
        if (!Integer.valueOf(EventStatusConstants.ON_SALE).equals(session.getStatus())
                || !Integer.valueOf(EventStatusConstants.ON_SALE).equals(event.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前场次不在可购票时间");
        }

        // 2. 尚未开售，或已经到达停售时间
        if (now.isBefore(session.getSaleStartTime())
                || (session.getSaleEndTime() != null && !now.isBefore(session.getSaleEndTime()))) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前场次不在可购票时间");
        }

        // 3. 已经开场
        if (!now.isBefore(session.getStartTime())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前场次不在可购票时间");
        }
    }

    /**
     * 消费者调用此方法，在事务中保存订单和门票。
     * 数据库操作失败时回滚，并将异常抛给消费者处理。
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveOrder(TicketOrder order, List<Long> holderUserIds, int purchaseLimit) {
        Long sessionId = order.getSessionId();
        Long buyerId = order.getBuyerUserId();
        int quantity = order.getQuantity();

        // 同场次消息由 Kafka 单分区顺序消费；库存扣减仍由带条件的原子更新保护。
        // 重复任务不重复扣库存，也不重建已取消的订单。
        TicketOrder existing = findIdempotentOrder(buyerId, order.getIdempotencyKey(), order.getRequestHash());
        if (existing != null) {
            return;
        }
        // 已失败释放的旧任务不能重新落库，防止迟到任务占用已经归还的资源。
        if (!reservationService.isReserved(order.getOrderNo())) {
            return;
        }
        // 落库失败时先让 Kafka 重试；最终失败的补偿由 KafkaConsumerConfig 处理。

        // 1. 条件扣库存：available_stock >= quantity 才允许扣减
        if (eventSessionMapper.decreaseStock(sessionId, quantity) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "场次库存不足");
        }

        // 2. 条件占买家额度，待支付和已支付合计不能超过限购数
        buyerQuotaMapper.ensureExists(sessionId, buyerId);
        if (buyerQuotaMapper.reserve(sessionId, buyerId, quantity, purchaseLimit) != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "超过该场次买家累计限购数量");
        }

        // 3. 保存订单，数据库自动生成的主键回填到 order.id
        if (!save(order)) {
            throw new BusinessException(ErrorCode.CONFLICT, "创建订单失败");
        }

        // 4. 为每位持票人保存一张门票，联合主键阻止同场次重复占用
        for (Long holderUserId : holderUserIds) {
            Ticket ticket = Ticket.builder()
                    .ticketCode(UUID.randomUUID().toString().replace("-", ""))
                    .orderId(order.getId())
                    .sessionId(sessionId)
                    .holderUserId(holderUserId)
                    .status(TicketStatusConstants.PENDING_PAYMENT)
                    .build();
            if (ticketMapper.insert(ticket) != 1) {
                throw new BusinessException(ErrorCode.CONFLICT, "创建门票失败");
            }

            try {
                holderClaimMapper.claim(sessionId, holderUserId, ticket.getId());
            } catch (DuplicateKeyException e) {
                throw new BusinessException(ErrorCode.CONFLICT, "持票人已占用该场次门票");
            }
        }
    }

    /** 请求重试只返回已有订单；同 key 不允许偷偷换场次或持票人。 */
    private TicketOrder findIdempotentOrder(Long buyerId, String keyHash, String requestHash) {
        TicketOrder order = query()
                .eq("buyer_user_id", buyerId)
                .eq("idempotency_key", keyHash)
                .one();
        if (order != null && !requestHash.equals(order.getRequestHash())) {
            throw new BusinessException(ErrorCode.CONFLICT, "相同 Idempotency-Key 不能用于不同下单内容");
        }
        return order;
    }

    /** Lua 结果转换为容易理解的业务提示。 */
    private void checkReservationResult(int result) {
        if (result == 0) {
            return; // 0：预占成功，可以继续落库
        }
        if (result == 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "场次库存尚未初始化");
        }
        if (result == 2) {
            throw new BusinessException(ErrorCode.CONFLICT, "场次库存不足");
        }
        if (result == 3) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "购买数量不合法");
        }
        if (result == 4) {
            throw new BusinessException(ErrorCode.CONFLICT, "超过该场次买家累计限购数量");
        }
        if (result == 5) {
            throw new BusinessException(ErrorCode.CONFLICT, "持票人已占用该场次门票");
        }
        if (result == 7) {
            throw new BusinessException(ErrorCode.CONFLICT, "相同 Idempotency-Key 不能用于不同下单内容");
        }
        throw new BusinessException(ErrorCode.CONFLICT, "预占结果异常，请使用相同请求标识重试");
    }

    //region 旧版本：数据库回滚后释放预占（保留供参考）
    /** Redis 不会跟随数据库自动回滚，只在数据库明确回滚后释放预占。 */
    /*private void releaseOnRollback(TicketOrder order) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    // 明确回滚后才能归还资源，Redis 不会跟随数据库自动回滚
                    reservationService.release(order, ReservationStatusConstants.RELEASED);
                } else if (status == STATUS_UNKNOWN) {
                    // 提交结果不确定时先核对，避免把实际已落库订单的库存退回
                    log.error("订单事务结果未知，需要核对预占记录，orderNo={}", order.getOrderNo());
                }
            }
        });
    }*/
    //endregion


    /**
     * 模拟支付：点击支付按钮后，将待支付订单和门票标记为已支付/有效。
     * 真实支付接入前，此方法只用于项目开发演示。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<TicketOrderDTO> mockPayment(Long buyerUserId, String orderNo) {
        // 1. 查询并锁定订单，统一校验登录用户和订单归属
        TicketOrder order = lockOrderForBuyer(buyerUserId, orderNo);

        //重复点击支付时直接返回当前订单，不再次修改订单或门票
        if (Integer.valueOf(OrderStatusConstants.PAID).equals(order.getStatus())) {
            return Result.ok(loadOrderForBuyer(buyerUserId, orderNo));
        }
        if (!Integer.valueOf(OrderStatusConstants.PENDING_PAYMENT).equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前订单状态不能支付");
        }

        // 到达支付期限即禁止支付，不能利用定时任务尚未扫描到的间隙继续支付
        LocalDateTime now = LocalDateTime.now();
        if (hasExpired(order, now)) {
            closeOrder(order, OrderStatusConstants.EXPIRED);
            // 这里返回失败而不抛异常，确保上面的关闭操作正常提交，不被事务回滚
            return Result.fail("订单已超时，请重新下单");
        }

        // 2. 将待支付订单改为已支付，并记录支付时间
        boolean success = update()
                .set("status", OrderStatusConstants.PAID)
                .set("paid_at", now)
                .eq("id", order.getId())
                .eq("status", OrderStatusConstants.PENDING_PAYMENT)
                .update();
        if (!success) {
            throw new BusinessException(ErrorCode.CONFLICT, "订单状态已变化，请刷新后重试");
        }

        // 3. 把订单内所有待支付门票改为有效门票
        UpdateWrapper<Ticket> ticketUpdate = new UpdateWrapper<Ticket>()
                .set("status", TicketStatusConstants.VALID)
                .eq("order_id", order.getId())
                .eq("status", TicketStatusConstants.PENDING_PAYMENT);
        int ticketsUpdated = ticketMapper.update(null, ticketUpdate);
        if (ticketsUpdated != order.getQuantity()) {
            throw new BusinessException(ErrorCode.CONFLICT, "订单门票状态异常，支付未完成");
        }

        // 4. 待支付额度转为已支付额度，累计占用数量不减少
        int quotaUpdated = buyerQuotaMapper.confirmPayment(
                order.getSessionId(), buyerUserId, order.getQuantity()
        );
        if (quotaUpdated != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "买家购票额度异常，支付未完成");
        }

        // 5. 返回更新后的订单详情
        return Result.ok(loadOrderForBuyer(buyerUserId, orderNo));
    }

    /**
     * 取消待支付订单，将门票置为取消并恢复场次库存。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<TicketOrderDTO> cancelOrder(Long buyerUserId, String orderNo) {
        // 1. 查询并锁定订单，统一校验登录用户和订单归属
        TicketOrder order = lockOrderForBuyer(buyerUserId, orderNo);

        // 已取消或已超时的订单不重复恢复数据库库存，Redis 释放脚本也支持重复调用
        if (Integer.valueOf(OrderStatusConstants.CANCELLED).equals(order.getStatus())
                || Integer.valueOf(OrderStatusConstants.EXPIRED).equals(order.getStatus())) {
            // 上次数据库已提交但 Redis 回补失败时，可以安全地再次尝试释放。
            releaseAfterCommit(order);
            return Result.ok(loadOrderForBuyer(buyerUserId, orderNo));
        }
        if (!Integer.valueOf(OrderStatusConstants.PENDING_PAYMENT).equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前订单状态不能取消");
        }

        // 2. 已到支付期限的记录为超时，主动提前取消的记录为取消
        int status = hasExpired(order, LocalDateTime.now())
                ? OrderStatusConstants.EXPIRED : OrderStatusConstants.CANCELLED;
        closeOrder(order, status);

        // 3. 返回更新后的订单详情
        return Result.ok(loadOrderForBuyer(buyerUserId, orderNo));
    }

    /**
     * 关闭超时订单。每笔订单单独开启事务，一笔失败不影响其他订单。
     * 定时任务通过注入的 Service 代理调用，不能用 this 调用绕过事务。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeExpiredOrder(String orderNo) {
        // 1. 扫描结果只作为候选，取得行锁后重新读取最新订单状态
        TicketOrder order = query().eq("order_no", orderNo).one();
        if (order == null) {
            return;
        }
        order = lockOrder(order);

        // 2. 支付或取消可能已经完成，重复扫描和多个实例执行时直接跳过
        if (!Integer.valueOf(OrderStatusConstants.PENDING_PAYMENT).equals(order.getStatus())
                || !hasExpired(order, LocalDateTime.now())) {
            return;
        }

        // 3. 复用取消订单的资源释放逻辑，订单状态记为“已超时”
        closeOrder(order, OrderStatusConstants.EXPIRED);
    }

    /** 到达支付截止时间即超时；兼容没有截止时间的历史订单。 */
    private boolean hasExpired(TicketOrder order, LocalDateTime now) {
        return order.getPayDeadline() != null && !now.isBefore(order.getPayDeadline());
    }

    /** 手动取消和超时关闭共用；调用前必须锁定订单并确认仍为待支付。 */
    private void closeOrder(TicketOrder order, int status) {
        // 1. 条件更新订单状态，保存关闭时间，防止重复处理
        LocalDateTime closedAt = LocalDateTime.now();
        boolean success = update()
                .set("status", status)
                .set("closed_at", closedAt)
                .eq("id", order.getId())
                .eq("status", OrderStatusConstants.PENDING_PAYMENT)
                .update();
        if (!success) {
            throw new BusinessException(ErrorCode.CONFLICT, "订单状态已变化，请刷新后重试");
        }

        // 2. 超时订单的门票同样置为已取消，不再具有入场资格
        UpdateWrapper<Ticket> ticketUpdate = new UpdateWrapper<Ticket>()
                .set("status", TicketStatusConstants.CANCELLED)
                .eq("order_id", order.getId())
                .eq("status", TicketStatusConstants.PENDING_PAYMENT);
        int ticketsUpdated = ticketMapper.update(null, ticketUpdate);
        if (ticketsUpdated != order.getQuantity()) {
            throw new BusinessException(ErrorCode.CONFLICT, "订单门票状态异常，关闭未完成");
        }

        // 3. 恢复数据库库存，SQL 防止库存超过场次总库存
        int stockUpdated = eventSessionMapper.increaseStock(
                order.getSessionId(), order.getQuantity());
        if (stockUpdated != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "恢复场次库存失败");
        }

        // 4. 释放数据库额度和持票资格；任一步失败都会回滚整个关闭事务
        int quotaUpdated = buyerQuotaMapper.release(
                order.getSessionId(), order.getBuyerUserId(), order.getQuantity()
        );
        if (quotaUpdated != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "购票资格释放失败");
        }
        int claimsDeleted = holderClaimMapper.releaseOrder(order.getId());
        if (claimsDeleted != order.getQuantity()) {
            throw new BusinessException(ErrorCode.CONFLICT, "购票资格释放失败");
        }
        // 5. 数据库提交成功后再释放 Redis，避免事务回滚却已归还库存
        releaseAfterCommit(order);
    }

    /** 数据库取消或超时关闭提交成功后，再原子释放 Redis 中的全部购票资源。 */
    private void releaseAfterCommit(TicketOrder order) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                // 取消和超时都沿用 CANCELLED 释放标记，同一幂等键仍返回原订单号
                reservationService.release(order, ReservationStatusConstants.CANCELLED);
            }
        });
    }

    /** 支付、取消接口共用的身份校验，买家必须来自登录态。 */
    private TicketOrder lockOrderForBuyer(Long buyerUserId, String orderNo) {
        // 1. 支付和取消共用这组校验，买家身份来自登录态
        if (buyerUserId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (orderNo == null || orderNo.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "订单号不能为空");
        }

        // 2. 查询订单，确认当前用户是下单买家
        TicketOrder order = query().eq("order_no", orderNo).one();
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (!buyerUserId.equals(order.getBuyerUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只有下单人可以操作订单");
        }

        return lockOrder(order);
    }

    /** 支付、取消、超时关闭统一按“场次 -> 订单”加锁，避免交叉执行和重复回补。 */
    private TicketOrder lockOrder(TicketOrder order) {
        eventSessionMapper.selectForUpdate(order.getSessionId());
        return query().eq("id", order.getId()).last("FOR UPDATE").one();
    }

    /** 使用已有详情查询组装订单响应。 */
    private TicketOrderDTO loadOrderForBuyer(Long buyerUserId, String orderNo) {
        TicketOrderDTO order = baseMapper.queryOrderByOrderNo(buyerUserId, orderNo);
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return order;
    }
}
