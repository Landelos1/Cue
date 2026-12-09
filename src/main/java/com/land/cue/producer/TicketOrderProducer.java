package com.land.cue.producer;

import cn.hutool.json.JSONUtil;
import com.land.cue.dto.TicketOrderMessage;
import jakarta.annotation.Resource;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * 订单消息生产者
 */
@Component
public class TicketOrderProducer {

    // 订单消息发送到这个 Topic
    private static final String TOPIC = "cue-ticket-order";

    @Resource
    private KafkaTemplate<String, String> kafkaTemplate;

    /**
     * 发送订单消息
     *
     * @param message 订单消息
     * @return Kafka 发送结果
     */
    public CompletableFuture<SendResult<String, String>> sendOrder(
            TicketOrderMessage message) {

        // 1. 使用订单号作为消息 Key
        String orderNo = message.getOrder().getOrderNo();

        // 2. 将订单消息转换成 JSON 字符串
        String json = JSONUtil.toJsonStr(message);

        // 3. 发送到 Kafka
        return kafkaTemplate.send(TOPIC, orderNo, json);
    }
}