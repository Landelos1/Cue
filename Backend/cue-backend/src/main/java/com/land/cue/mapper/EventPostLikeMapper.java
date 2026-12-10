package com.land.cue.mapper;

import org.apache.ibatis.annotations.*;

/** 点赞关系主键为 (post_id, user_id)，不会重复保存同一个用户的点赞。 */
public interface EventPostLikeMapper {
    @Select("SELECT EXISTS(SELECT 1 FROM tb_event_post_like WHERE post_id = #{postId} AND user_id = #{userId})")
    boolean exists(@Param("postId") Long postId, @Param("userId") Long userId);

    @Insert("INSERT INTO tb_event_post_like(post_id, user_id) VALUES(#{postId}, #{userId})")
    int insert(@Param("postId") Long postId, @Param("userId") Long userId);

    @Delete("DELETE FROM tb_event_post_like WHERE post_id = #{postId} AND user_id = #{userId}")
    int delete(@Param("postId") Long postId, @Param("userId") Long userId);
}
