package com.land.cue.utils;

/**
 * 门票状态，对应 tb_ticket.status。
 */
public class TicketStatusConstants {

    public static final int PENDING_PAYMENT = 0; // 待支付
    public static final int VALID = 1;           // 有效
    public static final int CHECKED_IN = 2;      // 已核验
    public static final int CANCELLED = 3;       // 已取消
    public static final int REFUNDED = 4;        // 已退款
}