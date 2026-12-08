package com.land.cue.service.impl;

import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.CreateOrderDTO;
import com.land.cue.dto.Result;
import com.land.cue.dto.TicketOrderDTO;
import com.land.cue.entity.*;
import com.land.cue.mapper.*;
import com.land.cue.service.TicketOrderService;
import com.land.cue.utils.EventStatusConstants;
import com.land.cue.utils.OrderStatusConstants;
import com.land.cue.utils.TicketStatusConstants;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class TicketOrderServiceImpl implements TicketOrderService {

    @Resource
    private EventSessionMapper eventSessionMapper;

    @Resource
    private EventMapper eventMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private TicketOrderMapper ticketOrderMapper;

    @Resource
    private TicketMapper ticketMapper;

    /**
     * 创建订单
     * @param buyerUserId 当前登录买家 ID
     * @param request
     * @return 新建订单号；详情由 GET /v1/orders/{orderNo} 查询
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public Result<String> createOrder(Long buyerUserId, CreateOrderDTO request) {
        // 1.买家 ID 已由 Controller 从 UserHolder 传入
        if (buyerUserId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        //2.从请求 DTO 中取出场次和持票人信息
        if (request == null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        Long sessionId = request.getSessionId();//场次id
        List<Long> holderUserIds = request.getHolderUserIds();//持票人id列表

        //3.校验下单信息
        if (sessionId == null || holderUserIds == null || holderUserIds.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.INVALID_REQUEST, "场次和持票人不能为空");
        }

        int quantity = holderUserIds.size();//购买数量

        //防止持票人id列表中有重复
        if(new HashSet<>(holderUserIds).size() != quantity){
            //利用HashSet去重后数量与购买数量比较
            throw  new BusinessException(
                    ErrorCode.INVALID_REQUEST,"持票人不能重复");
        }

        //查询场次和演出是否存在
        EventSession session = eventSessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "场次不存在");
        }
        Event event = eventMapper.selectById(session.getEventId());
        if (event == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "演出不存在");
        }
        //检查场次和演出状态、开售时间、停售时间及开场时间
        LocalDateTime now = LocalDateTime.now();
        if(!Integer.valueOf(EventStatusConstants.ON_SALE).equals(session.getStatus())
                || !Integer.valueOf(EventStatusConstants.ON_SALE).equals(event.getStatus())
                || now.isBefore(session.getSaleStartTime())
                || (session.getSaleEndTime() != null
                && !now.isBefore(session.getSaleEndTime()))
                || !now.isBefore(session.getStartTime())) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,"当前场次不在可购票时间");
        }

        //确认持票人都已经注册过
        // 根据持票人 ID 批量查询用户
        List<User> holders = userMapper.selectByIds(holderUserIds);
        // 查到的人数与请求人数不同，说明至少有一个持票人未注册
        if (holders.size() != quantity) {
            throw new BusinessException(
                    ErrorCode.NOT_FOUND, "存在未注册的持票人");
        }

        //4，扣减库存
        // 返回的是更新行数，不是剩余库存(库存不足时不会更新)
        int updated = eventSessionMapper.decreaseStock(sessionId, quantity);
        if (updated == 0) {
            throw new BusinessException(
                    ErrorCode.CONFLICT, "场次库存不足");
        }

        //5.创建订单
        long totalAmount = session.getTicketPrice() * quantity;//订单金额
        LocalDateTime createdAt = LocalDateTime.now();//创建时间

        //封装订单对象
        TicketOrder order = TicketOrder.builder()
                .orderNo("CUE" + UUID.randomUUID().toString().replace("-", ""))
                .buyerUserId(buyerUserId)
                .sessionId(sessionId)
                .quantity(quantity)
                .unitPrice(session.getTicketPrice())
                .totalAmount(totalAmount)
                .status(OrderStatusConstants.PENDING_PAYMENT)
                .payDeadline(createdAt.plusMinutes(15))
                .createdAt(createdAt)
                .updatedAt(createdAt)
                .build();

        //写入数据库
        int inserted = ticketOrderMapper.insert(order);
        if (inserted != 1) {
            throw new BusinessException(
                    ErrorCode.CONFLICT, "创建订单失败");
        }

        //6.为每位持票人创建一张待支付门票
        for (Long holderUserId : holderUserIds) {
            // 创建门票记录；每张票绑定一位持票人
            Ticket ticket = Ticket.builder()
                    .ticketCode(UUID.randomUUID().toString().replace("-", ""))
                    .orderId(order.getId())
                    .sessionId(sessionId)
                    .holderUserId(holderUserId)
                    .status(TicketStatusConstants.PENDING_PAYMENT)
                    .build();

            //写入 tb_ticket；成功后 ticket.id 会获得数据库生成的门票 ID
            int ticketInserted = ticketMapper.insert(ticket);
            if (ticketInserted != 1) {
                throw new BusinessException(
                        ErrorCode.CONFLICT, "创建门票失败");
            }

        }

        //7.创建接口只返回订单号，详细信息由独立 GET 接口查询
        return Result.ok(order.getOrderNo());
    }

    /**
     * 模拟支付：点击支付按钮后，将待支付订单和门票标记为已支付/有效。
     * 真实支付接入前，此方法只用于项目开发演示。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<TicketOrderDTO> mockPayment(Long buyerUserId, String orderNo) {
        //1.确认当前请求有登录用户和有效订单号
        if (buyerUserId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (orderNo == null || orderNo.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "订单号不能为空");
        }

        //2.根据订单号查询订单，只允许买家操作支付状态
        TicketOrder order = ticketOrderMapper.selectOne(
                new QueryWrapper<TicketOrder>().eq("order_no", orderNo));
        checkOrderOwner(order, buyerUserId);

        //重复点击支付时直接返回当前订单，不再次修改订单或门票
        if (Integer.valueOf(OrderStatusConstants.PAID).equals(order.getStatus())) {
            return Result.ok(loadOrderForBuyer(buyerUserId, orderNo));
        }
        if (!Integer.valueOf(OrderStatusConstants.PENDING_PAYMENT).equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前订单状态不能支付");
        }

        //3.将待支付订单改为已支付，并记录支付时间
        int orderUpdated = ticketOrderMapper.update(
                null,
                new LambdaUpdateWrapper<TicketOrder>()
                        .eq(TicketOrder::getId, order.getId())
                        .eq(TicketOrder::getStatus, OrderStatusConstants.PENDING_PAYMENT)
                        .set(TicketOrder::getStatus, OrderStatusConstants.PAID)
                        .set(TicketOrder::getPaidAt, LocalDateTime.now()));
        if (orderUpdated != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "订单状态已变化，请刷新后重试");
        }

        //4.把订单内所有待支付门票改为有效门票
        int ticketsUpdated = ticketMapper.update(
                null,
                new LambdaUpdateWrapper<Ticket>()
                        .eq(Ticket::getOrderId, order.getId())
                        .eq(Ticket::getStatus, TicketStatusConstants.PENDING_PAYMENT)
                        .set(Ticket::getStatus, TicketStatusConstants.VALID));
        if (ticketsUpdated != order.getQuantity()) {
            throw new BusinessException(ErrorCode.CONFLICT, "订单门票状态异常，支付未完成");
        }

        //5.查询并返回更新后的订单详情
        return Result.ok(loadOrderForBuyer(buyerUserId, orderNo));
    }

    /**
     * 取消待支付订单，将门票置为取消并恢复场次库存。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<TicketOrderDTO> cancelOrder(Long buyerUserId, String orderNo) {
        //1.确认当前请求有登录用户和有效订单号
        if (buyerUserId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (orderNo == null || orderNo.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "订单号不能为空");
        }

        //2.查询订单并校验只有下单买家可以取消
        TicketOrder order = ticketOrderMapper.selectOne(
                new QueryWrapper<TicketOrder>().eq("order_no", orderNo));
        checkOrderOwner(order, buyerUserId);

        //重复点击取消时直接返回当前订单，不重复恢复库存
        if (Integer.valueOf(OrderStatusConstants.CANCELLED).equals(order.getStatus())) {
            return Result.ok(loadOrderForBuyer(buyerUserId, orderNo));
        }
        if (!Integer.valueOf(OrderStatusConstants.PENDING_PAYMENT).equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前订单状态不能取消");
        }

        //3.先将订单从待支付改为已取消；条件更新避免对非待支付订单释放库存
        LocalDateTime closedAt = LocalDateTime.now();
        int orderUpdated = ticketOrderMapper.update(
                null,
                new LambdaUpdateWrapper<TicketOrder>()
                        .eq(TicketOrder::getId, order.getId())
                        .eq(TicketOrder::getStatus, OrderStatusConstants.PENDING_PAYMENT)
                        .set(TicketOrder::getStatus, OrderStatusConstants.CANCELLED)
                        .set(TicketOrder::getClosedAt, closedAt));
        if (orderUpdated != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "订单状态已变化，请刷新后重试");
        }

        //4.将该订单待支付门票标记为已取消
        int ticketsUpdated = ticketMapper.update(
                null,
                new LambdaUpdateWrapper<Ticket>()
                        .eq(Ticket::getOrderId, order.getId())
                        .eq(Ticket::getStatus, TicketStatusConstants.PENDING_PAYMENT)
                        .set(Ticket::getStatus, TicketStatusConstants.CANCELLED));
        if (ticketsUpdated != order.getQuantity()) {
            throw new BusinessException(ErrorCode.CONFLICT, "订单门票状态异常，取消未完成");
        }

        //5.恢复取消订单释放的库存；SQL 防止库存超过场次总库存
        int stockUpdated = eventSessionMapper.increaseStock(
                order.getSessionId(), order.getQuantity());
        if (stockUpdated != 1) {
            throw new BusinessException(ErrorCode.CONFLICT, "恢复场次库存失败");
        }

        //6.查询并返回更新后的订单详情
        return Result.ok(loadOrderForBuyer(buyerUserId, orderNo));
    }

    /** 校验订单存在，且当前用户是下单买家。 */
    private void checkOrderOwner(TicketOrder order, Long buyerUserId) {
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (!buyerUserId.equals(order.getBuyerUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只有下单人可以操作订单");
        }
    }

    /** 使用已有详情查询组装订单响应。 */
    private TicketOrderDTO loadOrderForBuyer(Long buyerUserId, String orderNo) {
        TicketOrderDTO order = ticketOrderMapper.queryOrderByOrderNo(buyerUserId, orderNo);
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return order;
    }
}
