package com.land.cue.dto;

import lombok.Data;

/** 个人中心首页汇总；user 使用安全 DTO，不包含密码。 */
@Data
public class UserProfileSummaryDTO {

    private UserDTO user; // 当前登录用户
    private Long orderCount; // 订单数
    private Long followedEventCount; // 关注演出数
    private Long postCount; // 社区动态数
}
