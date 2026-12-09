package com.land.cue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 演出票务订单实体，对应 tb_ticket_order 表。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("tb_ticket_order")
public class TicketOrder implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id; // 数据库订单 ID

    @TableField("order_no")
    private String orderNo; // 面向前端展示的业务订单号

    @TableField("buyer_user_id")
    private Long buyerUserId; // 当前登录的买家 ID

    @TableField("session_id")
    private Long sessionId; // 购买的场次 ID

    private Integer quantity; // 订单票数

    @TableField("unit_price")
    private Long unitPrice; // 下单时单价快照，单位分

    @TableField("total_amount")
    private Long totalAmount; // 订单总金额快照，单位分

    private Integer status; // 订单状态码

    @TableField("idempotency_key")
    private String idempotencyKey; // 前端本次请求唯一键的 SHA-256 摘要

    @TableField("request_hash")
    private String requestHash; // 场次和排序后持票人的摘要，用于校验幂等重试

    @TableField("pay_deadline")
    private LocalDateTime payDeadline; // 支付截止时间

    @TableField("paid_at")
    private LocalDateTime paidAt; // 支付时间

    @TableField("closed_at")
    private LocalDateTime closedAt; // 取消或超时时间

    @TableField("created_at")
    private LocalDateTime createdAt; // 创建时间

    @TableField("updated_at")
    private LocalDateTime updatedAt; // 修改时间
}
