package com.land.cue.utils;

/**
 * 订单状态，对应 tb_ticket_order.status。
 */
public class OrderStatusConstants {

    public static final int PENDING_PAYMENT = 0; // 待支付
    public static final int PAID = 1;            // 已支付
    public static final int CANCELLED = 2;       // 已取消
    public static final int EXPIRED = 3;         // 已超时
    public static final int REFUNDED = 4;        // 已退款
}