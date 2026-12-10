package com.land.cue.service.impl;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.EventDTO;
import com.land.cue.dto.Result;
import com.land.cue.entity.Event;
import com.land.cue.mapper.EventMapper;
import com.land.cue.service.EventService;
import com.land.cue.service.EventRankService;
import com.land.cue.utils.CacheClient;
import com.land.cue.utils.EventStatusConstants;
import com.land.cue.utils.RedisConstants;
import com.land.cue.utils.RedisData;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class EventServiceImpl implements EventService {

    @Resource
    private EventMapper eventMapper;

    @Resource
    private EventRankService rankService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private CacheClient cacheClient;

    @Resource(name = "cacheRebuildExecutor")
    private ThreadPoolTaskExecutor cacheRebuildExecutor;

    /**
     * 校验锁中的标识，只有当前任务仍然持有这把锁时才删除。
     * 比较和删除通过 Lua 原子执行。
     */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT =
            new DefaultRedisScript<>("""
                if redis.call('get', KEYS[1]) == ARGV[1] then
                    return redis.call('del', KEYS[1])
                end
                return 0
                """, Long.class);

    /**
     * 查询演出详情，根据热点集合选择缓存策略。
     *
     * @param eventId 演出 ID
     * @return 演出详情
     */
    @Override
    public Result<EventDTO> queryEventById(Long eventId) {

        checkEventId(eventId);

        // 1. 判断当前演出是否在热点集合中
        boolean hot = Boolean.TRUE.equals(
                stringRedisTemplate.opsForSet().isMember(
                        RedisConstants.HOT_EVENT_IDS_KEY,
                        eventId.toString()
                )
        );

        // 2. 热点演出，读取逻辑过期缓存
        if (hot) {
            return queryEventWithLogicalExpire(eventId);
        }

        // 3. 普通演出，沿用原来的缓存查询
        return queryEventWithPassThrough(eventId);
    }

    /**
     * 修改演出信息，沿用 HMDP 的“先更新数据库，再删除缓存”。
     * @param event 包含演出 ID 和需要修改的字段；未传入的字段保持原值
     * @return 操作结果；最新详情通过查询接口获取
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> updateEvent(Event event) {
        // 1. 校验演出 ID，以及本次需要修改的分类、名称和状态
        checkEventId(event == null ? null : event.getId());
        if (event.getCategoryId() != null && !eventMapper.categoryExists(event.getCategoryId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "演出分类不存在");
        }
        if (event.getTitle() != null && StrUtil.isBlank(event.getTitle())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "演出名称不能为空");
        }
        if (event.getStatus() != null && (event.getStatus() < EventStatusConstants.DRAFT
                || event.getStatus() > EventStatusConstants.CANCELLED)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "演出状态不合法");
        }

        // 2. 使用 MyBatis-Plus 更新数据库，创建时间不允许修改
        event.setCreatedAt(null);
        event.setUpdatedAt(LocalDateTime.now());
        if (eventMapper.updateById(event) != 1) {
            throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
        }

        // 3. 事务提交成功后删除普通、热点缓存，下一次查询时再回填
        deleteEventCacheAfterCommit(event.getId(), false);
        return Result.ok();
    }

    /**
     * 删除演出，只允许删除没有场次、关注和关联动态的数据。
     * @param eventId 演出 ID
     * @return 操作结果
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> deleteEvent(Long eventId) {
        // 1. 检查关联数据；已有场次和订单的演出应停售，不能直接删除
        checkEventId(eventId);
        if (eventMapper.hasRelatedData(eventId)) {
            throw new BusinessException(ErrorCode.CONFLICT, "演出存在场次、关注或关联动态，不能直接删除");
        }

        // 2. 先删除数据库记录，失败时抛出异常，不执行缓存删除
        if (eventMapper.deleteById(eventId) != 1) {
            throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
        }

        // 3. 提交成功后删除缓存，并移除已删除演出的热点标记
        deleteEventCacheAfterCommit(eventId, true);
        return Result.ok();
    }

    /** 数据库事务提交成功后才删缓存，避免其他请求在提交前读到旧数据并回填。 */
    private void deleteEventCacheAfterCommit(Long eventId, boolean deleted) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                stringRedisTemplate.delete(List.of(
                        RedisConstants.CACHE_EVENT_KEY + eventId,
                        RedisConstants.CACHE_HOT_EVENT_KEY + eventId
                ));
                // 演出的名称、分类或状态变化后，榜单也需要重新加载
                rankService.clearRankCache();
                if (deleted) {
                    stringRedisTemplate.opsForSet().remove(
                            RedisConstants.HOT_EVENT_IDS_KEY, eventId.toString());
                }
            }
        });
    }

    /** 查询、修改和删除共用的演出 ID 校验。 */
    private void checkEventId(Long eventId) {
        if (eventId == null || eventId <= 0) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "演出 ID 不合法");
        }
    }

    /**
     * 普通演出详情查询。
     * 使用真实 TTL、空值缓存和随机过期时间。
     */
    private Result<EventDTO> queryEventWithPassThrough(Long eventId) {
        //1.拼接当前演出缓存的key
        String key = RedisConstants.CACHE_EVENT_KEY + eventId;

        //2.查询redis
        String eventJson = stringRedisTemplate.opsForValue().get(key);
        //2.1查到缓存
        //2.2命中正常缓存(正常有值的)
        if (StrUtil.isNotBlank(eventJson)) {
            //将JSON反序列化
            EventDTO event = JSONUtil.toBean(eventJson, EventDTO.class);
            return Result.ok(event);
        }
        //2.3命中空值缓存("")
        if (eventJson != null) {
            throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
        }

        //3.未查到缓存，查询数据库
        EventDTO event = eventMapper.queryEventById(
                eventId,                        // 查询指定演出
                null,                           // 不限定场次所在城市
                null,                           // 关注热度不限定统计时间
                EventStatusConstants.ON_SALE,   // 展示信息从可售场次中计算
                EventStatusConstants.DRAFT      // 排除草稿演出
        );
        //3.1未查到数据,进行空值缓存,抛出业务异常(防止缓存穿透)
        if (event == null) {
            long ttl = TimeUnit.MINUTES.toSeconds(RedisConstants.CACHE_NULL_TTL) + RandomUtil.randomLong(0, RedisConstants.CACHE_TTL_RANDOM_SECONDS + 1);
            stringRedisTemplate.opsForValue().set(key, "", ttl, TimeUnit.SECONDS);
            throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
        }

        //4.查到数据，先把数据保存到redis缓存,并设置随机过期时间(防止缓存雪崩)
        /*long ttl = TimeUnit.MINUTES.toSeconds(RedisConstants.CACHE_EVENT_TTL) + RandomUtil.randomLong(0, RedisConstants.CACHE_TTL_RANDOM_SECONDS + 1);
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(event), ttl, TimeUnit.SECONDS);*/
        cacheClient.set(
                key,
                event,
                RedisConstants.CACHE_EVENT_TTL,
                TimeUnit.MINUTES
        );

        //5.返回
        return Result.ok(event);
    }


    /**
     * 查询热点演出缓存，并判断是否逻辑过期。
     * 缓存被删除时同步加载；逻辑过期时异步刷新并返回旧数据。
     *
     * @param eventId 演出 ID
     * @return 演出详情
     */
    private Result<EventDTO> queryEventWithLogicalExpire(Long eventId) {

        // 1. 拼接热点缓存 key
        String key = RedisConstants.CACHE_HOT_EVENT_KEY + eventId;

        // 2. 查询热点缓存
        String eventJson = stringRedisTemplate.opsForValue().get(key);

        // 3. 更新后热点缓存已被删除，首次查询获取锁，同步查库并回填
        if (eventJson == null) {
            String lockKey = RedisConstants.LOCK_HOT_EVENT_KEY + eventId;
            String lockValue = UUID.randomUUID().toString();
            if (!tryLock(lockKey, lockValue)) {
                return Result.fail("演出信息正在加载，请稍后重试");
            }
            try {
                // 获取锁后再检查一次，其他请求可能已经完成回填
                eventJson = stringRedisTemplate.opsForValue().get(key);
                if (eventJson == null) {
                    EventDTO event = refreshHotEventCache(eventId, key);
                    if (event == null) {
                        throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
                    }
                    return Result.ok(event);
                }
            } finally {
                unlock(lockKey, lockValue);
            }
        }

        // 4. 命中空值缓存，说明之前查询确认过演出不存在
        if (StrUtil.isBlank(eventJson)) {
            throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
        }

        // 5. 解析包装对象，获取演出数据和逻辑过期时间
        RedisData redisData = JSONUtil.toBean(
                eventJson,
                RedisData.class
        );

        // data 的声明类型是 Object，JSON 解析后实际是 JSONObject
        // 再将 JSONObject 转换为 EventDTO
        EventDTO event = JSONUtil.toBean(
                (JSONObject) redisData.getData(),
                EventDTO.class
        );

        // 6. 尚未逻辑过期，直接返回
        if (redisData.getExpireTime().isAfter(LocalDateTime.now())) {
            return Result.ok(event);
        }

        // 7. 已逻辑过期，尝试获取锁并提交后台刷新任务
        rebuildHotEventAsync(eventId, key);

        // 8. 当前请求不等待数据库查询完成，直接返回旧数据
        return Result.ok(event);
    }


    /**
     * 查询数据库，重新生成热点演出缓存。
     *
     * @param eventId 演出 ID
     * @param key 热点缓存 key
     */
    private EventDTO refreshHotEventCache(Long eventId, String key) {

        // 1. 查询数据库，获取最新演出信息
        EventDTO event = eventMapper.queryEventById(
                eventId,
                null,
                null,
                EventStatusConstants.ON_SALE,
                EventStatusConstants.DRAFT
        );

        // 2. 演出已不存在或变为草稿，使用空值缓存替换旧数据
        if (event == null) {
            long ttl = TimeUnit.MINUTES.toSeconds(
                    RedisConstants.CACHE_NULL_TTL
            ) + RandomUtil.randomLong(
                    0, RedisConstants.CACHE_TTL_RANDOM_SECONDS + 1
            );

            stringRedisTemplate.opsForValue().set(
                    key, "", ttl, TimeUnit.SECONDS
            );
            return null;
        }

       /* // 3. 计算新的逻辑有效期，并增加随机时间
        long ttl = TimeUnit.MINUTES.toSeconds(
                RedisConstants.CACHE_HOT_EVENT_TTL
        ) + RandomUtil.randomLong(
                0, RedisConstants.CACHE_TTL_RANDOM_SECONDS + 1
        );

        // 4. 包装最新演出信息和新的逻辑过期时间
        RedisData redisData = new RedisData();
        redisData.setData(event);
        redisData.setExpireTime(LocalDateTime.now().plusSeconds(ttl));

        // 5. 覆盖旧缓存，不设置物理 TTL
        stringRedisTemplate.opsForValue().set(
                key, JSONUtil.toJsonStr(redisData)
        );*/
        // 3. 存在,保存热点缓存，工具内部包装数据和逻辑过期时间
        cacheClient.setWithLogicalExpire(
                key,
                event,
                RedisConstants.CACHE_HOT_EVENT_TTL,
                TimeUnit.MINUTES
        );
        return event;
    }

    /** 首次加载和后台重建共用同一把锁，避免热点缓存未命中时并发查库。 */
    private boolean tryLock(String lockKey, String lockValue) {
        return Boolean.TRUE.equals(stringRedisTemplate.opsForValue().setIfAbsent(
                lockKey, lockValue, RedisConstants.LOCK_HOT_EVENT_TTL, TimeUnit.SECONDS));
    }

    /**
     * 只释放当前任务持有的锁。
     *
     * @param lockKey 锁的 key
     * @param lockValue 当前任务的随机标识
     */
    private void unlock(String lockKey, String lockValue) {
        try {
            stringRedisTemplate.execute(
                    UNLOCK_SCRIPT,
                    Collections.singletonList(lockKey),
                    lockValue
            );
        } catch (Exception e) {
            // 释放失败时由锁的过期时间兜底
            log.warn("缓存重建锁释放失败，key={}", lockKey, e);
        }
    }

    /**
     * 尝试异步重建热点缓存。
     * 只有获得锁的请求才提交任务，其余请求直接使用旧数据。
     */
    private void rebuildHotEventAsync(Long eventId, String key) {

        // 1. 拼接锁 key，并生成当前任务的唯一标识
        String lockKey = RedisConstants.LOCK_HOT_EVENT_KEY + eventId;
        String lockValue = UUID.randomUUID().toString();

        // 2. 尝试获取锁：key 不存在时才写入，同时设置有效期
        boolean locked = tryLock(lockKey, lockValue);

        // 3. 获取失败，说明已经有其他任务在重建
        if (!locked) {
            return;
        }

        try {
            // 4. 获取成功，把重建任务交给后台线程
            cacheRebuildExecutor.execute(() -> {
                try {
                    // 5. 再次读取缓存，避免根据之前读到的旧状态重复刷新
                    String latestJson =
                            stringRedisTemplate.opsForValue().get(key);

                    if (latestJson != null) {

                        // 已被更新为空值缓存，不需要再查数据库
                        if (StrUtil.isBlank(latestJson)) {
                            return;
                        }

                        RedisData latestData = JSONUtil.toBean(
                                latestJson, RedisData.class
                        );

                        // 已被其他任务刷新，不需要重复重建
                        if (latestData.getExpireTime()
                                .isAfter(LocalDateTime.now())) {
                            return;
                        }
                    }

                    // 6. 仍然过期或缓存已丢失，查询数据库并更新缓存
                    refreshHotEventCache(eventId, key);

                    log.info("热点演出缓存重建完成，eventId={}", eventId);

                } catch (Exception e) {
                    // 查库失败时保留旧缓存，后续请求再尝试刷新
                    log.error(
                            "热点演出缓存重建失败，eventId={}", eventId, e
                    );
                } finally {
                    // 7. 后台任务结束，释放自己持有的锁
                    unlock(lockKey, lockValue);
                }
            });

        } catch (TaskRejectedException e) {
            // 线程池繁忙，任务没有提交成功，需要在这里释放锁
            unlock(lockKey, lockValue);
            log.warn("缓存重建线程池繁忙，eventId={}", eventId);
        }
    }
}


