package com.land.cue.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.Result;
import com.land.cue.entity.EventPost;
import com.land.cue.entity.EventPostComment;
import com.land.cue.mapper.EventPostCommentMapper;
import com.land.cue.service.EventPostCommentService;
import com.land.cue.service.EventPostService;
import com.land.cue.utils.CommunityConstants;
import com.land.cue.utils.UserHolder;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 评论单独处理，不在发布动态或查询 Feed 时混入评论写入逻辑。 */
@Service
public class EventPostCommentServiceImpl extends ServiceImpl<EventPostCommentMapper, EventPostComment>
        implements EventPostCommentService {
    @Resource
    private EventPostService postService;

    @Override
    public Result<List<EventPostComment>> queryComments(Long postId, int current, int limit) {
        EventPost post = postService.getById(postId);
        if (post == null || !Integer.valueOf(CommunityConstants.NORMAL).equals(post.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "动态不存在或已删除");
        }
        Page<EventPostComment> page = new Page<>(current, limit);
        List<EventPostComment> comments = baseMapper.queryComments(page, postId);
        return Result.ok(comments, page.getTotal());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Long> addComment(Long postId, EventPostComment request) {
        Long userId = UserHolder.getUserId();
        // 1. 先锁动态再处理评论，和删除动态、点赞保持同样的加锁顺序
        lockPost(postId);
        if (request.getParentId() != null) {
            EventPostComment parent = getById(request.getParentId());
            if (parent == null || !postId.equals(parent.getPostId())
                    || !Integer.valueOf(CommunityConstants.NORMAL).equals(parent.getStatus())) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "回复的评论不存在或不属于当前动态");
            }
        }
        // 2. 只取正文和父评论 ID，作者和状态不能由客户端指定
        EventPostComment comment = new EventPostComment();
        comment.setPostId(postId);
        comment.setUserId(userId);
        comment.setParentId(request.getParentId());
        comment.setContent(request.getContent().trim());
        comment.setStatus(CommunityConstants.NORMAL);
        comment.setCreatedAt(LocalDateTime.now());
        comment.setUpdatedAt(comment.getCreatedAt());
        if (!save(comment)) {
            throw new BusinessException(ErrorCode.CONFLICT, "发表评论失败");
        }
        // 3. 评论和评论数同事务更新，避免出现只有评论但数量没增加的情况
        postService.update().setSql("comment_count = comment_count + 1").eq("id", postId).update();
        return Result.ok(comment.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> deleteComment(Long postId, Long commentId) {
        Long userId = UserHolder.getUserId();
        lockPost(postId);
        EventPostComment comment = getById(commentId);
        if (comment == null || !postId.equals(comment.getPostId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "评论不存在");
        }
        if (!userId.equals(comment.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只能删除自己的评论");
        }
        // 重复删除不会反复减少评论数；回复保留，只隐藏被删除的这一条
        if (Integer.valueOf(CommunityConstants.NORMAL).equals(comment.getStatus())) {
            update().set("status", CommunityConstants.DELETED).eq("id", commentId).update();
            postService.update().setSql("comment_count = comment_count - 1").eq("id", postId).update();
        }
        return Result.ok();
    }

    private void lockPost(Long postId) {
        EventPost post = postService.query().eq("id", postId).last("FOR UPDATE").one();
        if (post == null || !Integer.valueOf(CommunityConstants.NORMAL).equals(post.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "动态不存在或已删除");
        }
    }
}
