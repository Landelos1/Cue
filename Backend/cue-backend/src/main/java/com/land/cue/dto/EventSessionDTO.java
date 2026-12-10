package com.land.cue.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 演出场次展示信息；在场次实体字段基础上增加场馆名称和城市。
 */
@Data
public class EventSessionDTO {

    private Long id; // 场次 ID
    private Long eventId; // 演出 ID
    private Long venueId; // 场馆 ID
    private String venueName; // 场馆名称，来自 tb_venue
    private String city; // 场馆所在城市，来自 tb_venue
    private LocalDateTime startTime; // 开场时间
    private LocalDateTime saleStartTime; // 开售时间
    private LocalDateTime saleEndTime; // 停售时间
    private Long ticketPriceCents; // 单张票价，单位分
    private Integer totalStock; // 场次总票数
    private Integer availableStock; // 当前可售数，仅供展示
    private Integer purchaseLimit; // 买家在本场次累计限购数
    private String status; // 场次状态名称
}
