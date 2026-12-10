package com.land.cue.service;

import com.land.cue.dto.Result;
import com.land.cue.entity.EventPostComment;

import java.util.List;

public interface EventPostCommentService {
    Result<List<EventPostComment>> queryComments(Long postId, int current, int limit);
    Result<Long> addComment(Long postId, EventPostComment request);
    Result<Void> deleteComment(Long postId, Long commentId);
}
