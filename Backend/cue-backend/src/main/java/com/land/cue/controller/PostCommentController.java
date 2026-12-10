package com.land.cue.controller;

import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.Result;
import com.land.cue.entity.EventPostComment;
import com.land.cue.service.EventPostCommentService;
import com.land.cue.utils.CommunityConstants;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 评论独立于动态接口，查询、发表和删除分别调用。 */
@RestController
@RequestMapping("/v1/community/posts/{postId}/comments")
public class PostCommentController {
    @Resource
    private EventPostCommentService commentService;

    /** 公开读取评论，按最新评论倒序分页。 */
    @GetMapping
    public Result<List<EventPostComment>> list(@PathVariable Long postId,
                                              @RequestParam(defaultValue = "1") int current,
                                              @RequestParam(defaultValue = "10") int limit) {
        if (current < 1 || limit < 1 || limit > CommunityConstants.MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "页码必须大于 0，limit 必须在 1～50 之间");
        }
        return commentService.queryComments(postId, current, limit);
    }

    /** 登录后发表评论，parentId 可选；只返回评论 ID。 */
    @PostMapping
    public Result<Long> add(@PathVariable Long postId, @Valid @RequestBody EventPostComment comment) {
        return commentService.addComment(postId, comment);
    }

    /** 只允许评论作者删除自己的评论。 */
    @DeleteMapping("/{commentId}")
    public Result<Void> delete(@PathVariable Long postId, @PathVariable Long commentId) {
        return commentService.deleteComment(postId, commentId);
    }
}
