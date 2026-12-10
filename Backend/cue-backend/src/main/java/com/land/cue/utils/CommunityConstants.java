package com.land.cue.utils;

/** 动态和评论共用的状态、分页限制。 */
public class CommunityConstants {
    public static final int NORMAL = 0;  // 正常可见
    public static final int HIDDEN = 1;  // 隐藏
    public static final int DELETED = 2; // 作者删除，保留数据库记录
    public static final int MAX_PAGE_SIZE = 50; // 单次最多返回 50 条
    public static final int MAX_MEDIA_COUNT = 9; // 一条动态最多上传 9 张图片
}
