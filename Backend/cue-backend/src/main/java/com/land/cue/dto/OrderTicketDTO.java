package com.land.cue.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

/** 订单内展示的门票信息；不返回内部核验票码。 */
@Data
public class OrderTicketDTO {

    @JsonIgnore
    private Long id; // 内部组装门票列表时使用，不返回给前端
    @JsonIgnore
    private Long holderUserId; // 内部持票人 ID，不返回给前端
    private String holderNickname; // 持票人昵称
    private String maskedPhone; // 脱敏手机号
    private String status; // 门票状态名称
}
