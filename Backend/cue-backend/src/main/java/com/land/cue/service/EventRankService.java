package com.land.cue.service;

import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.EventDTO;
import com.land.cue.dto.Result;
import com.land.cue.mapper.EventMapper;
import com.land.cue.utils.EventStatusConstants;
import com.land.cue.utils.RedisConstants;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.DefaultTypedTuple;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** 演出热度榜：Redis ZSet 排序，数据库只在缓存未命中时聚合关注数。 */
@Service
public class EventRankService {
    @Resource
    private EventMapper eventMapper;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    public Result<List<EventDTO>> queryHotEvents(String city, String period, int limit) {
        LocalDateTime since = periodStart(period);
        String key = RedisConstants.EVENT_RANK_KEY + period;
        // 1. 读取已排序的 ID 和关注数；缺失时按当前周期从数据库重建
        Set<TypedTuple<String>> ranking = stringRedisTemplate.opsForZSet().reverseRangeWithScores(key, 0, -1);
        if (ranking == null || ranking.isEmpty()) {
            rebuildRank(key, since);
            ranking = stringRedisTemplate.opsForZSet().reverseRangeWithScores(key, 0, -1);
        }
        if (ranking == null || ranking.isEmpty()) {
            return Result.ok(List.of(), 0L);
        }

        // 2. 先取得全国顺序，再在数据库筛选城市和有效演出，最后限制条数
        // 不能先取全国前 20，再筛城市，否则会漏掉该城市真正的前 20
        Map<Long, Long> scores = new LinkedHashMap<>();
        for (TypedTuple<String> tuple : ranking) {
            if (!"empty".equals(tuple.getValue())) {
                scores.put(Long.valueOf(tuple.getValue()), tuple.getScore().longValue());
            }
        }
        if (scores.isEmpty()) {
            return Result.ok(List.of(), 0L);
        }
        List<EventDTO> events = eventMapper.queryRankedEvents(
                new ArrayList<>(scores.keySet()), city, limit, EventStatusConstants.ON_SALE);
        events.forEach(event -> event.setHeatScore(scores.get(event.getId())));
        return Result.ok(events, events.size());
    }

    /** 沿用原接口：day 是今天，week/month 是最近一周/一个月的有效关注。 */
    private LocalDateTime periodStart(String period) {
        LocalDateTime now = LocalDateTime.now();
        return switch (period) {
            case "day" -> now.toLocalDate().atStartOfDay();
            case "week" -> now.minusWeeks(1);
            case "month" -> now.minusMonths(1);
            default -> throw new BusinessException(ErrorCode.INVALID_REQUEST, "period 只能是 day、week 或 month");
        };
    }

    /** 用短期快照维护滚动周期，关注数为 0 的已发布演出也参与排序。 */
    private void rebuildRank(String key, LocalDateTime since) {
        Set<TypedTuple<String>> tuples = new HashSet<>();
        for (EventDTO event : eventMapper.queryHeatScores(since)) {
            tuples.add(new DefaultTypedTuple<>(event.getId().toString(), event.getHeatScore().doubleValue()));
        }
        // 空榜也缓存，避免空数据库下每次请求都回源；读取时过滤标记
        if (tuples.isEmpty()) {
            tuples.add(new DefaultTypedTuple<>("empty", -1D));
        }
        // 先完整写临时 Key，再原子替换，避免请求读到只写了一半的榜单
        String tempKey = key + ":building:" + UUID.randomUUID();
        stringRedisTemplate.opsForZSet().add(tempKey, tuples);
        stringRedisTemplate.expire(tempKey, RedisConstants.EVENT_RANK_TTL, TimeUnit.SECONDS);
        stringRedisTemplate.rename(tempKey, key);
    }

    /** 关注关系或演出信息变化后调用；新榜单留到下次查询时生成。 */
    public void clearRankCache() {
        stringRedisTemplate.delete(List.of(
                RedisConstants.EVENT_RANK_KEY + "day",
                RedisConstants.EVENT_RANK_KEY + "week",
                RedisConstants.EVENT_RANK_KEY + "month"));
    }
}
