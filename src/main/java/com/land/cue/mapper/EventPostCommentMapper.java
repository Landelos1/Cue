package com.land.cue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.cue.entity.EventPostComment;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface EventPostCommentMapper extends BaseMapper<EventPostComment> {
    /** 查询指定动态的可见评论，并补上作者昵称和头像。 */
    List<EventPostComment> queryComments(Page<EventPostComment> page, @Param("postId") Long postId);
}
