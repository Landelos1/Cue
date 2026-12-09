package com.land.cue.dto;

import com.land.cue.entity.TicketOrder;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 发送到 Kafka 的订单消息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketOrderMessage {

    /**
     * 订单信息，包含订单号、买家、场次、金额等
     */
    private TicketOrder order;

    /**
     * 持票人 ID 列表，后台需要为每个人创建门票
     */
    private List<Long> holderUserIds;

    /**
     * 场次的买家累计限购数
     */
    private Integer purchaseLimit;
}