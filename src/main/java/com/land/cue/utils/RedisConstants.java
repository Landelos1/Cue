package com.land.cue.utils;

public class RedisConstants {

    public static final String LOGIN_CODE_KEY = "cue:login:code:";
    public static final Long LOGIN_CODE_TTL = 2L; // 验证码有效期，分钟

    public static final String LOGIN_USER_KEY = "cue:login:token:";
    public static final Long LOGIN_USER_TTL = 30L; // token 空闲有效期，分钟

    public static final String USER_NICK_NAME_PREFIX = "Cue_";

    // 演出详情缓存前缀，实际 key 例如：cue:cache:event:1
    public static final String CACHE_EVENT_KEY = "cue:cache:event:";

    // 演出详情缓存有效期，单位：分钟
    public static final Long CACHE_EVENT_TTL = 5L;

    // 空值缓存有效期，单位：分钟
    public static final Long CACHE_NULL_TTL = 2L;

    // 缓存额外增加的随机时间上限，单位：秒
    public static final Long CACHE_TTL_RANDOM_SECONDS = 60L;

    // 热点演出 ID 集合，Redis 类型为 Set
    public static final String HOT_EVENT_IDS_KEY = "cue:cache:event:hot:ids";

    // 热点演出详情缓存前缀，保存 data 和 expireTime
    public static final String CACHE_HOT_EVENT_KEY = "cue:cache:event:hot:";

    // 热点演出缓存的逻辑有效期，单位：分钟
    public static final Long CACHE_HOT_EVENT_TTL = 5L;

    // 热点演出缓存重建锁，不同演出使用不同的锁
    public static final String LOCK_HOT_EVENT_KEY = "cue:lock:event:hot:";

    // 重建锁有效期，单位：秒，防止程序异常后锁一直存在
    public static final Long LOCK_HOT_EVENT_TTL = 30L;

    // 场次可售库存前缀，例如：cue:ticket:stock:1
    public static final String TICKET_STOCK_KEY = "cue:ticket:stock:";

    public static final String TICKET_BUYER_KEY = "cue:ticket:buyer:"; // Hash：买家累计占用张数
    public static final String TICKET_HOLDER_KEY = "cue:ticket:holder:"; // Hash：持票人 -> 占用订单号
    public static final String TICKET_READY_KEY = "cue:ticket:ready:"; // 完整购票数据初始化标记
    public static final String TICKET_REQUEST_KEY = "cue:ticket:request:"; // 买家 + 幂等键摘要
    public static final String TICKET_RESERVATION_KEY = "cue:ticket:reservation:"; // 每笔订单的预占记录
}
