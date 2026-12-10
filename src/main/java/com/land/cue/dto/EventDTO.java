package com.land.cue.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 演出展示数据。
 * 用于接收演出与分类、场次、场馆联表查询后的结果。
 */
@Data
public class EventDTO {

    private Long id; // 演出 ID
    private String title; // 演出名称
    private String subtitle; // 副标题或艺人信息
    private String description; // 演出介绍
    private String category; // 分类名称
    private String city; // 场次所在城市
    private String venueName; // 场馆名称
    private String coverUrl; // 封面图片地址
    private String status; // 状态名称：DRAFT、ON_SALE、CLOSED、FINISHED、CANCELLED
    private Long heatScore; // 热度值，初期按关注数计算
    private Long startingPriceCents; // 可售场次最低价，单位分
    private LocalDateTime firstSessionTime; // 最近场次开场时间
    private Boolean followedByMe; // 当前用户是否关注；公共缓存读取后单独补充，匿名为 false
    private String organizer; // 主办方，详情可展示
}
