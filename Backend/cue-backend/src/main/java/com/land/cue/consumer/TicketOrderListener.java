package com.land.cue.consumer;

import cn.hutool.json.JSONUtil;
import com.land.cue.dto.TicketOrderMessage;
import com.land.cue.service.TicketOrderService;
import jakarta.annotation.Resource;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * 订单消息消费者
 */
@Component
public class TicketOrderListener {

    @Resource
    private TicketOrderService ticketOrderService;

    /**
     * 接收订单消息，并调用订单业务完成数据库落单。
     * 异常交给 KafkaConsumerConfig 重试，最终失败时核对订单并释放预占。
     *
     * @param json Kafka 中的订单 JSON 字符串
     */
    @KafkaListener(topics = "cue-ticket-order")
    public void handleOrder(String json) {
        // 1. 将消息转换成订单消息对象
        TicketOrderMessage message = JSONUtil.toBean(
                json,
                TicketOrderMessage.class
        );

        // 2. 调用订单 Service，在事务中保存订单和门票
        ticketOrderService.saveOrder(
                message.getOrder(),
                message.getHolderUserIds(),
                message.getPurchaseLimit()
        );
    }
}
