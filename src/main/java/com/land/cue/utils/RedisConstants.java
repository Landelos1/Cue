package com.land.cue.utils;

public class RedisConstants {

    public static final String LOGIN_CODE_KEY = "cue:login:code:";
    public static final Long LOGIN_CODE_TTL = 2L; // 验证码有效期，分钟

    public static final String LOGIN_USER_KEY = "cue:login:token:";
    public static final Long LOGIN_USER_TTL = 3000L; // token 空闲有效期，分钟

    // 用户资料缓存；只缓存昵称和头像，不用于判断登录状态
    public static final String USER_PROFILE_KEY = "cue:cache:user:profile:";
    public static final Long USER_PROFILE_TTL = 30L; // 用户资料缓存有效期，分钟

    // 持票人手机号查询限流；按当前登录用户计数，避免批量枚举账号
    public static final String USER_LOOKUP_LIMIT_KEY = "cue:limit:user:lookup:";
    public static final long USER_LOOKUP_LIMIT_TTL_SECONDS = 60L;
    public static final long USER_LOOKUP_MAX_REQUESTS = 20L;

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
    public static final String TICKET_REQUEST_KEY = "cue:ticket:request:"; // 买家 + 幂等键摘要
    public static final String TICKET_RESERVATION_KEY = "cue:ticket:reservation:"; // 每笔订单的预占记录

    public static final String POST_LIKED_KEY = "cue:community:liked:"; // ZSet：动态 -> 点赞用户，分数为点赞时间
    public static final String USER_FOLLOWS_KEY = "cue:community:follows:"; // Set：用户 -> 关注的用户 ID
    public static final String FEED_KEY = "cue:community:feed:"; // ZSet：粉丝收件箱，成员为动态 ID

    public static final String EVENT_RANK_KEY = "cue:event:rank:"; // ZSet：周期 -> 演出 ID，score 为关注数
    public static final long EVENT_RANK_TTL = 60L; // 榜单缓存有效期，秒；到期重新计算滚动周期
}
