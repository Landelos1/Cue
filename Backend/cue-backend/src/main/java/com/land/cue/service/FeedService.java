package com.land.cue.service;

import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.Result;
import com.land.cue.dto.ScrollResult;
import com.land.cue.entity.EventPost;
import com.land.cue.utils.RedisConstants;
import com.land.cue.utils.UserHolder;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 与 HMDP 相同的推模式 Feed：发布时写粉丝收件箱，读取时按时间滚动查询。 */
@Service
public class FeedService {
    @Resource
    private EventPostService postService;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 查询关注 Feed。
     * @param max 上一页返回的 minTime；第一页不传，使用当前时间
     * @param offset 已读过多少条与 max 相同时间的记录，第一页传 0
     * @param limit 本页最多读取多少条收件箱记录
     */
    public Result<ScrollResult<EventPost>> queryFeed(Long max, int offset, int limit) {
        Long userId = UserHolder.getUserId();
        if (max == null) {
            max = System.currentTimeMillis();
        }
        if (max < 0 || offset < 0) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Feed 游标不能为负数");
        }

        // 1. 从自己的收件箱按时间倒序取 ID；同毫秒可能存在多条动态
        Set<ZSetOperations.TypedTuple<String>> tuples = stringRedisTemplate.opsForZSet()
                .reverseRangeByScoreWithScores(RedisConstants.FEED_KEY + userId, 0, max, offset, limit);
        if (tuples == null || tuples.isEmpty()) {
            return Result.ok(new ScrollResult<>(List.of(), max, offset, false));
        }

        // 2. 记录最小时间戳和同分记录数，下一页从这里继续读取
        List<Long> ids = new ArrayList<>(tuples.size());
        long minTime = 0;
        int sameTimeCount = 0;
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            ids.add(Long.valueOf(tuple.getValue()));
            long time = tuple.getScore().longValue();
            sameTimeCount = time == minTime ? sameTimeCount + 1 : 1;
            minTime = time;
        }
        // 同一毫秒跨了多页时，偏移量要累加，不能每页都从 0 开始
        int nextOffset = minTime == max ? offset + sameTimeCount : sameTimeCount;

        // 3. 按 Redis 顺序查正文；删除或取关的数据不展示，但仍计入已读取的游标
        List<EventPost> posts = postService.queryPostsByIds(ids, true);
        return Result.ok(new ScrollResult<>(posts, minTime, nextOffset, tuples.size() == limit));
    }
}
