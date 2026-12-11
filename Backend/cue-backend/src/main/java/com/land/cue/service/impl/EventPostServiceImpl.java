package com.land.cue.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.Result;
import com.land.cue.entity.Event;
import com.land.cue.entity.EventPost;
import com.land.cue.entity.EventPostMedia;
import com.land.cue.entity.Follow;
import com.land.cue.mapper.EventMapper;
import com.land.cue.mapper.EventPostLikeMapper;
import com.land.cue.mapper.EventPostMapper;
import com.land.cue.mapper.EventPostMediaMapper;
import com.land.cue.mapper.FollowMapper;
import com.land.cue.service.EventPostService;
import com.land.cue.utils.*;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 动态发布、查询、删除、点赞；评论和 Feed 的读取由各自的业务类处理。 */
@Service
public class EventPostServiceImpl extends ServiceImpl<EventPostMapper, EventPost> implements EventPostService {
    @Resource
    private EventMapper eventMapper;
    @Resource
    private EventPostLikeMapper likeMapper;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private FollowMapper followMapper;
    @Resource
    private EventPostMediaMapper mediaMapper;

    @Override
    public Result<List<EventPost>> queryHotPosts(int current, int limit) {
        Page<EventPost> page = new Page<>(current, limit);
        List<EventPost> posts = baseMapper.queryHotPosts(page, viewerId());
        fillMediaUrls(posts);
        fillLikeStatus(posts);
        return Result.ok(posts, page.getTotal());
    }

    @Override
    public Result<EventPost> queryPost(Long postId) {
        List<EventPost> posts = queryPostsByIds(List.of(postId), false);
        if (posts.isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "动态不存在或已删除");
        }
        return Result.ok(posts.get(0));
    }

    @Override
    public List<EventPost> queryPostsByIds(List<Long> ids, boolean followingOnly) {
        if (ids.isEmpty()) {
            return List.of();
        }
        List<EventPost> posts = baseMapper.queryByIds(ids, viewerId(), followingOnly);
        fillMediaUrls(posts);
        fillLikeStatus(posts);
        return posts;
    }

    /** 保存成功只返回动态 ID，详情由独立查询接口获取。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Long> publish(EventPost request) {
        Long userId = UserHolder.getUserId();
        // 1. 可选关联演出，但不能引用不存在或未发布的演出
        if (request.getEventId() != null) {
            Event event = eventMapper.selectById(request.getEventId());
            if (event == null || Integer.valueOf(EventStatusConstants.DRAFT).equals(event.getStatus())) {
                throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
            }
        }

        // 2. 只接收正文、演出 ID 和已上传图片 URL；作者、计数、状态由服务端填写
        List<String> mediaUrls = normalizeMediaUrls(request.getMediaUrls());
        EventPost post = new EventPost();
        post.setUserId(userId);
        post.setEventId(request.getEventId());
        post.setContent(request.getContent().trim());
        post.setLikeCount(0);
        post.setCommentCount(0);
        post.setStatus(CommunityConstants.NORMAL);
        post.setCreatedAt(LocalDateTime.now());
        post.setUpdatedAt(post.getCreatedAt());
        if (!save(post)) {
            throw new BusinessException(ErrorCode.CONFLICT, "发布动态失败");
        }

        // 3. 动态和图片在同一个事务中保存，任一部分失败都会一起回滚
        saveMedia(post.getId(), mediaUrls);

        // 4. 提交后再推送，避免粉丝拿到尚未提交或已回滚的动态 ID
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                pushToFollowers(post);
            }
        });
        return Result.ok(post.getId());
    }

    /** 校验图片地址并保留前端提交的顺序。 */
    private List<String> normalizeMediaUrls(List<String> mediaUrls) {
        if (mediaUrls == null || mediaUrls.isEmpty()) {
            return List.of();
        }
        if (mediaUrls.size() > CommunityConstants.MAX_MEDIA_COUNT) {
            throw new BusinessException(
                    ErrorCode.INVALID_REQUEST,
                    "一条动态最多上传 " + CommunityConstants.MAX_MEDIA_COUNT + " 张图片");
        }

        Set<String> uniqueUrls = new LinkedHashSet<>();
        for (String mediaUrl : mediaUrls) {
            if (mediaUrl == null || mediaUrl.isBlank() || mediaUrl.length() > 512
                    || (!mediaUrl.startsWith("http://") && !mediaUrl.startsWith("https://"))) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "图片地址不合法");
            }
            uniqueUrls.add(mediaUrl.trim());
        }
        if (uniqueUrls.size() != mediaUrls.size()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "动态图片不能重复");
        }
        return new ArrayList<>(uniqueUrls);
    }

    /** 将动态图片按顺序写入媒体表。 */
    private void saveMedia(Long postId, List<String> mediaUrls) {
        for (int i = 0; i < mediaUrls.size(); i++) {
            EventPostMedia media = new EventPostMedia();
            media.setPostId(postId);
            media.setMediaUrl(mediaUrls.get(i));
            media.setSortOrder(i);
            mediaMapper.insert(media);
        }
    }

    /** 批量查询图片并组装到动态对象，避免每条动态单独查库。 */
    private void fillMediaUrls(List<EventPost> posts) {
        if (posts.isEmpty()) {
            return;
        }

        List<Long> postIds = posts.stream()
                .map(EventPost::getId)
                .toList();
        Map<Long, List<String>> mediaMap = mediaMapper.queryByPostIds(postIds)
                .stream()
                .collect(Collectors.groupingBy(
                        EventPostMedia::getPostId,
                        Collectors.mapping(EventPostMedia::getMediaUrl, Collectors.toList())
                ));

        posts.forEach(post -> post.setMediaUrls(
                mediaMap.getOrDefault(post.getId(), List.of())));
    }

    /** 和 HMDP 的 saveBlog 一样，发布成功后把动态 ID 推入每位粉丝的收件箱。 */
    private void pushToFollowers(EventPost post) {
        List<Follow> fans = followMapper.selectList(new QueryWrapper<Follow>()
                .eq("follow_user_id", post.getUserId()));
        long now = System.currentTimeMillis();
        for (Follow fan : fans) {
            stringRedisTemplate.opsForZSet().add(
                    RedisConstants.FEED_KEY + fan.getUserId(), post.getId().toString(), now);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> deletePost(Long postId) {
        Long userId = UserHolder.getUserId();
        EventPost post = query().eq("id", postId).last("FOR UPDATE").one();
        if (post == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "动态不存在");
        }
        if (!userId.equals(post.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只能删除自己的动态");
        }
        // 1. 软删除动态，Feed 中已有的 ID 不需要遍历所有粉丝收件箱清理
        boolean deleted = update().set("status", CommunityConstants.DELETED)
                .eq("id", postId)
                .update();
        if (!deleted) {
            throw new BusinessException(ErrorCode.CONFLICT, "删除动态失败");
        }

        // 2. 删除数据库中的图片地址；OSS 文件按当前策略保留
        mediaMapper.deleteByPostId(postId);
        return Result.ok();
    }

    /** PUT 点赞、DELETE 取消点赞共用内部逻辑；重复请求不会重复增减计数。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> likePost(Long postId, boolean like) {
        Long userId = UserHolder.getUserId();
        // 1. 锁定动态，串行处理该动态的点赞和删除，数据库关系是判断依据
        EventPost post = query().eq("id", postId).last("FOR UPDATE").one();
        if (post == null || !Integer.valueOf(CommunityConstants.NORMAL).equals(post.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "动态不存在或已删除");
        }
        boolean liked = likeMapper.exists(postId, userId);
        if (like != liked) {
            // 2. 关系和计数在同一个事务里更新，失败一起回滚
            if (like) {
                likeMapper.insert(postId, userId);
            } else {
                likeMapper.delete(postId, userId);
            }
            update().setSql(like ? "like_count = like_count + 1" : "like_count = like_count - 1")
                    .eq("id", postId).update();
        }

        // 3. 提交后同步 Redis ZSet，和 HMDP 一样用点赞时间作为 score
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                String key = RedisConstants.POST_LIKED_KEY + postId;
                if (like) {
                    stringRedisTemplate.opsForZSet().addIfAbsent(key, userId.toString(), System.currentTimeMillis());
                } else {
                    stringRedisTemplate.opsForZSet().remove(key, userId.toString());
                }
            }
        });
        return Result.ok();
    }

    /** Pipeline 批量查询点赞状态，减少逐条查询的网络往返；未命中仍由数据库兜底。 */
    private void fillLikeStatus(List<EventPost> posts) {
        Long userId = viewerId();
        if (userId == null || posts.isEmpty()) {
            return;
        }

        // 1. 一次提交整页的 ZSCORE，返回结果与动态列表顺序一致
        byte[] member = userId.toString().getBytes(StandardCharsets.UTF_8);
        List<Object> scores = stringRedisTemplate.executePipelined((RedisCallback<Object>) connection -> {
            for (EventPost post : posts) {
                byte[] key = (RedisConstants.POST_LIKED_KEY + post.getId()).getBytes(StandardCharsets.UTF_8);
                connection.zSetCommands().zScore(key, member);
            }
            return null; // Pipeline 回调必须返回 null，结果由 executePipelined 收集
        });

        // 2. 对应填回每条动态，Redis 没有记录时保留数据库查询结果
        for (int i = 0; i < posts.size(); i++) {
            EventPost post = posts.get(i);
            // 数据库同时兜底 Redis 缓存丢失；不把用户敏感资料返回给其他人
            post.setLikedByMe(scores.get(i) != null || Boolean.TRUE.equals(post.getLikedByMe()));
        }
    }

    private Long viewerId() {
        return UserHolder.getUser() == null ? null : UserHolder.getUser().getId();
    }
}
