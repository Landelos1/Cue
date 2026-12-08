package com.land.cue.utils;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.json.JSONUtil;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * 通用缓存工具。
 * 负责缓存读写，不处理演出等具体业务。
 */
@Component
public class CacheClient {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 写入普通缓存，设置带随机值的物理过期时间。
     *
     * @param key 缓存 key
     * @param value 需要缓存的业务对象
     * @param time 基础有效期
     * @param unit 基础有效期的时间单位
     */
    public void set(
            String key, Object value, long time, TimeUnit unit) {

        // 1. 计算有效期，统一转换成秒并增加随机时间
        long ttl = randomTtl(time, unit);

        // 2. 对象转成 JSON，写入 Redis 并设置物理 TTL
        stringRedisTemplate.opsForValue().set(
                key,
                JSONUtil.toJsonStr(value),
                ttl,
                TimeUnit.SECONDS
        );
    }

    /**
     * 写入逻辑过期缓存，保留旧数据供过期后读取。
     *
     * @param key 缓存 key
     * @param value 需要缓存的业务对象
     * @param time 基础逻辑有效期
     * @param unit 基础逻辑有效期的时间单位
     */
    public void setWithLogicalExpire(
            String key, Object value, long time, TimeUnit unit) {

        // 1. 计算逻辑有效期，同样增加随机时间
        long ttl = randomTtl(time, unit);

        // 2. 包装业务数据和逻辑过期时间
        RedisData redisData = new RedisData();
        redisData.setData(value);
        redisData.setExpireTime(
                LocalDateTime.now().plusSeconds(ttl)
        );

        // 3. 不设置物理 TTL，逻辑过期后仍然保留旧数据
        stringRedisTemplate.opsForValue().set(
                key,
                JSONUtil.toJsonStr(redisData)
        );
    }

    /**
     * 将基础有效期转换成秒，并增加随机时间。
     */
    private long randomTtl(long time, TimeUnit unit) {
        return unit.toSeconds(time)
                + RandomUtil.randomLong(
                0,
                RedisConstants.CACHE_TTL_RANDOM_SECONDS + 1
        );
    }
}