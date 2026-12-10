package com.land.cue.dto;

import lombok.Data;

/** 手机号精确查询到的持票人信息，只返回购票选择需要的字段。 */
@Data
public class TicketHolderDTO {

    private Long userId; // 下单接口使用的内部用户 ID，不在页面展示
    private String nickName; // 用户昵称
    private String icon; // 头像地址
    private String maskedPhone; // 脱敏手机号
}
