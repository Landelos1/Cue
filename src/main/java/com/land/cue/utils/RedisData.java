package com.land.cue.utils;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 逻辑过期缓存的包装对象。
 * 只用于存储 Redis 数据，不对应数据库表。
 */
@Data
public class RedisData {

    // 实际缓存的业务数据，例如 EventDTO
    private Object data;

    // 逻辑过期时间，到达这个时间后需要刷新缓存
    private LocalDateTime expireTime;
}