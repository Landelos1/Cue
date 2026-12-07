package com.land.cue.dto;

import lombok.Data;

/** 订单内展示的门票信息；不返回内部核验票码。 */
@Data
public class OrderTicketDTO {

    private Long id; // 门票 ID
    private Long holderUserId; // 持票人用户 ID
    private String status; // 门票状态名称
}
