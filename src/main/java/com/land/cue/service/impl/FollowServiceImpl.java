package com.land.cue.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.Result;
import com.land.cue.entity.Follow;
import com.land.cue.entity.User;
import com.land.cue.mapper.FollowMapper;
import com.land.cue.mapper.UserMapper;
import com.land.cue.service.FollowService;
import com.land.cue.utils.RedisConstants;
import com.land.cue.utils.UserHolder;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 关注关系写数据库，并同步到 Redis Set；发布动态时按数据库关系查询粉丝。 */
@Service
public class FollowServiceImpl extends ServiceImpl<FollowMapper, Follow> implements FollowService {
    @Resource
    private UserMapper userMapper;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> follow(Long followUserId, boolean follow) {
        Long userId = UserHolder.getUserId();
        if (userId.equals(followUserId)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "不能关注自己");
        }
        // 1. 同一用户的关注操作串行执行，重复 PUT 不会插入多条关注关系
        userMapper.selectOne(new QueryWrapper<User>().eq("id", userId).last("FOR UPDATE"));
        if (userMapper.selectById(followUserId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        QueryWrapper<Follow> pair = new QueryWrapper<Follow>()
                .eq("user_id", userId).eq("follow_user_id", followUserId);
        if (follow) {
            if (!baseMapper.exists(pair)) {
                Follow relation = new Follow();
                relation.setUserId(userId);
                relation.setFollowUserId(followUserId);
                if (!save(relation)) {
                    throw new BusinessException(ErrorCode.CONFLICT, "关注失败，请重试");
                }
            }
        } else {
            baseMapper.delete(pair);
        }

        // 2. 提交后才更新 Redis，防止数据库回滚却已改变关注状态
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                String key = RedisConstants.USER_FOLLOWS_KEY + userId;
                if (follow) {
                    stringRedisTemplate.opsForSet().add(key, followUserId.toString());
                } else {
                    stringRedisTemplate.opsForSet().remove(key, followUserId.toString());
                }
            }
        });
        return Result.ok();
    }

    @Override
    public Result<Boolean> isFollow(Long followUserId) {
        Long userId = UserHolder.getUserId();
        boolean cached = Boolean.TRUE.equals(stringRedisTemplate.opsForSet()
                .isMember(RedisConstants.USER_FOLLOWS_KEY + userId, followUserId.toString()));
        // Redis Set 未命中时查询数据库，兼容历史关注关系和缓存丢失
        return Result.ok(cached || query().eq("user_id", userId)
                .eq("follow_user_id", followUserId).exists());
    }
}
