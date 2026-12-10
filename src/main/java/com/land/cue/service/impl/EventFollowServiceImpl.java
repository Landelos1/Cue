package com.land.cue.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.EventDTO;
import com.land.cue.dto.Result;
import com.land.cue.entity.Event;
import com.land.cue.mapper.EventFollowMapper;
import com.land.cue.mapper.EventMapper;
import com.land.cue.service.EventFollowService;
import com.land.cue.service.EventRankService;
import com.land.cue.utils.EventStatusConstants;
import com.land.cue.utils.RedisConstants;
import com.land.cue.utils.UserHolder;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 演出关注与用户关注分别处理；关系存数据库，榜单由 Redis 缓存。 */
@Service
public class EventFollowServiceImpl implements EventFollowService {
    @Resource
    private EventMapper eventMapper;
    @Resource
    private EventFollowMapper eventFollowMapper;
    @Resource
    private EventRankService rankService;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> follow(Long eventId, boolean follow) {
        Long userId = UserHolder.getUserId();
        // 1. 先锁演出，再查关注关系；并发重复 PUT 也只能保存一条关系
        Event event = eventMapper.selectOne(new QueryWrapper<Event>()
                .eq("id", eventId).last("FOR UPDATE"));
        if (event == null || Integer.valueOf(EventStatusConstants.DRAFT).equals(event.getStatus())) {
            throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
        }

        // 2. PUT 表示关注，DELETE 表示取关，重复操作不会反转状态或重复计分
        int changed = 0;
        if (follow) {
            if (!eventFollowMapper.exists(userId, eventId)) {
                changed = eventFollowMapper.insert(userId, eventId);
            }
        } else {
            changed = eventFollowMapper.delete(userId, eventId);
        }

        // 3. 只有关系发生变化且事务提交成功，才使榜单缓存失效
        if (changed > 0) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    rankService.clearRankCache();
                    // 详情中的总关注数也已变化；只删缓存，下次查询时回填
                    stringRedisTemplate.delete(List.of(
                            RedisConstants.CACHE_EVENT_KEY + eventId,
                            RedisConstants.CACHE_HOT_EVENT_KEY + eventId));
                }
            });
        }
        return Result.ok();
    }

    @Override
    public Result<Boolean> isFollow(Long eventId) {
        Long userId = UserHolder.getUserId();
        Event event = eventMapper.selectById(eventId);
        if (event == null || Integer.valueOf(EventStatusConstants.DRAFT).equals(event.getStatus())) {
            throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
        }
        return Result.ok(eventFollowMapper.exists(userId, eventId));
    }

    @Override
    public void fillFollowStatus(List<EventDTO> events) {
        if (events.isEmpty()) {
            return;
        }
        // 匿名用户统一返回 false；登录用户只做一次批量查询
        Set<Long> followedIds = UserHolder.getUser() == null ? Set.of() : new HashSet<>(
                eventFollowMapper.queryFollowedIds(UserHolder.getUserId(),
                        events.stream().map(EventDTO::getId).toList()));
        for (EventDTO event : events) {
            event.setFollowedByMe(followedIds.contains(event.getId()));
        }
    }
}
