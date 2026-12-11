package com.land.cue.config;

import cn.hutool.json.JSONUtil;
import com.land.cue.dto.TicketOrderMessage;
import com.land.cue.entity.TicketOrder;
import com.land.cue.service.TicketOrderService;
import com.land.cue.service.TicketReservationService;
import com.land.cue.utils.ReservationStatusConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** 订单消费失败时先重试，最终失败后核对数据库并释放预占。 */
@Slf4j
@Configuration
public class KafkaConsumerConfig {

    @Bean
    public DefaultErrorHandler orderErrorHandler(
            TicketOrderService orderService,
            TicketReservationService reservationService) {
        return new DefaultErrorHandler((record, exception) -> {
            // 1. 只有消费重试耗尽才会到这里，此时 saveOrder 的事务已经结束
            TicketOrderMessage message = JSONUtil.toBean(
                    record.value().toString(), TicketOrderMessage.class);
            TicketOrder order = message.getOrder();
            if (order == null || order.getOrderNo() == null) {
                // 无法确认订单身份时保留消息，不能随意释放资源或跳过
                throw new IllegalStateException("订单消息缺少订单号，无法补偿", exception);
            }

            // 2. 提交成功但响应异常、重复消息等情况下，不能退回已落库订单的库存
            // 数据库查询失败也会抛异常，让 Kafka 保留消息继续重试
            if (orderService.query().eq("order_no", order.getOrderNo()).exists()) {
                log.warn("订单已落库，跳过失败补偿，orderNo={}", order.getOrderNo());
                return;
            }

            // 3. 数据库没有订单才释放；Lua 保证重复补偿不会多返库存
            // 释放失败必须抛异常，避免提交消费位置后丢失补偿机会
            if (!reservationService.release(order, ReservationStatusConstants.RELEASED)) {
                throw new IllegalStateException(
                        "订单预占释放失败，等待重新消费：" + order.getOrderNo(), exception);
            }
            log.error("订单消费最终失败，预占已释放，orderNo={}，partition={}，offset={}",
                    order.getOrderNo(), record.partition(), record.offset(), exception);
        }, new FixedBackOff(1000L, 2L)); // 首次消费失败后，间隔 1 秒再重试 2 次
    }
}
