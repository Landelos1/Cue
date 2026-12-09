package com.land.cue.task;

import com.land.cue.entity.TicketOrder;
import com.land.cue.service.TicketOrderService;
import com.land.cue.utils.OrderStatusConstants;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** 定时扫描已过支付期限的订单，调用订单业务释放库存和购票资格。 */
@Slf4j
@Component
public class TicketOrderTimeoutTask {

    @Resource
    private TicketOrderService ticketOrderService;

    /** 启动 30 秒后开始扫描，每轮完成后间隔 30 秒再次执行。 */
    @Scheduled(initialDelay = 30, fixedDelay = 30, timeUnit = TimeUnit.SECONDS)
    public void closeExpiredOrders() {
        // 1. 每次最多查询 100 笔，利用已有的“状态 + 支付期限”索引控制扫描范围
        List<TicketOrder> orders = ticketOrderService.query()
                .select("order_no")
                .eq("status", OrderStatusConstants.PENDING_PAYMENT)
                .le("pay_deadline", LocalDateTime.now())
                .orderByAsc("pay_deadline")
                .last("LIMIT 100")
                .list();

        // 2. 逐单调用 Service，每笔独立事务；行锁和状态复查保证多实例重复扫描也安全
        for (TicketOrder order : orders) {
            try {
                ticketOrderService.closeExpiredOrder(order.getOrderNo());
            } catch (Exception e) {
                // 数据库关闭失败会回滚，仍为待支付，下轮继续扫描；不阻断其他订单
                log.error("超时订单关闭失败，orderNo={}", order.getOrderNo(), e);
            }
        }
    }
}
