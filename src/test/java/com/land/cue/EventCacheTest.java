package com.land.cue;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.json.JSONUtil;
import com.land.cue.dto.EventDTO;
import com.land.cue.mapper.EventMapper;
import com.land.cue.utils.EventStatusConstants;
import com.land.cue.utils.RedisConstants;
import com.land.cue.utils.RedisData;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
public class EventCacheTest {

    @Resource
    private EventMapper eventMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 手动预热热点演出缓存。
     * 先保存缓存，再将演出 ID 加入热点集合。
     */
    @Test
//    @Disabled("手动预热时临时移除此注解，运行后恢复")
    void preheatHotEvent() {

        // 1. 指定需要预热的演出，替换为数据库中实际存在的 ID
        Long eventId = 4L;

        // 2. 查询演出详情
        EventDTO event = eventMapper.queryEventById(
                eventId,                        // 指定演出
                null,                           // 不限制城市
                null,                           // 不限制关注统计时间
                EventStatusConstants.ON_SALE,   // 关联可售场次
                EventStatusConstants.DRAFT      // 排除草稿演出
        );

        // 3. 检查测试数据，演出不存在时停止执行
        assertNotNull(event, "演出不存在或尚未发布，请检查 eventId");

        // 4. 计算逻辑有效期，单位：秒
        long ttl = TimeUnit.MINUTES.toSeconds(
                RedisConstants.CACHE_HOT_EVENT_TTL
        ) + RandomUtil.randomLong(
                0, RedisConstants.CACHE_TTL_RANDOM_SECONDS + 1
        );

        // 5. 包装演出数据和逻辑过期时间
        RedisData redisData = new RedisData();
        redisData.setData(event);
        redisData.setExpireTime(LocalDateTime.now().plusSeconds(ttl));

        // 6. 写入热点缓存，不设置物理 TTL，保留过期后的旧数据
        String key = RedisConstants.CACHE_HOT_EVENT_KEY + eventId;

        stringRedisTemplate.opsForValue().set(
                key,
                JSONUtil.toJsonStr(redisData)
        );

        // 7. 缓存准备完成，再加入热点演出集合
        stringRedisTemplate.opsForSet().add(
                RedisConstants.HOT_EVENT_IDS_KEY,
                eventId.toString()
        );
    }
}