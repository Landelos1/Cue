package com.land.cue.dto;

import lombok.Data;

/** 个人中心统计数字，由数据库聚合查询生成。 */
@Data
public class UserProfileStatsDTO {

    private Long orderCount; // 用户作为买家或持票人关联的订单数
    private Long followedEventCount; // 关注的演出数
    private Long postCount; // 用户发布且未删除的动态数
}
