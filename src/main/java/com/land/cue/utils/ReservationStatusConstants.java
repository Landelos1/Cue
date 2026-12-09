package com.land.cue.utils;

/** Redis 只记录资源是否占用、为何释放；订单是否落库及是否支付以数据库为准。 */
public class ReservationStatusConstants {
    public static final String RESERVED = "RESERVED"; // 资源已占用，创建成功后也保持此状态
    public static final String RELEASED = "RELEASED"; // 创建订单回滚，资源已释放，同请求可重试
    public static final String CANCELLED = "CANCELLED"; // 订单取消，资源已释放
}
