package com.land.cue.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 订单展示信息，由订单、场次、演出和场馆数据组合而成。 */
@Data
@Builder
@NoArgsConstructor  // MyBatis 映射查询结果时需要无参构造
@AllArgsConstructor
public class TicketOrderDTO {

    @JsonIgnore
    private Long id; // 数据库订单 ID
    private String orderNo; // 对外订单号
    @JsonIgnore
    private Long buyerUserId; // 下单用户 ID，不直接返回给前端
    private Boolean buyer; // 当前登录用户是否为下单人
    private Long eventId; // 演出 ID
    private String eventTitle; // 演出名称
    private Long sessionId; // 场次 ID
    private LocalDateTime sessionStartTime; // 开场时间
    private String venueName; // 场馆名称
    private Integer quantity; // 订单票数
    private Long unitPriceCents; // 下单时单价快照，单位分
    private Long totalAmountCents; // 订单金额快照，单位分
    private String status; // 订单状态名称
    private LocalDateTime createdAt; // 下单时间
    private LocalDateTime payDeadline; // 支付截止时间
    @Builder.Default
    private List<OrderTicketDTO> tickets = new ArrayList<>(); // 当前用户可见的票项
}
