package com.land.cue.utils;

/**
 * 演出和场次状态常量，对应 tb_event.status、tb_event_session.status 字段。
 */
public class EventStatusConstants {

    public static final int DRAFT = 0;     // 草稿
    public static final int ON_SALE = 1;   // 已发布，可展示
    public static final int CLOSED = 2;    // 停售
    public static final int FINISHED = 3;  // 已结束
    public static final int CANCELLED = 4; // 已取消
}
