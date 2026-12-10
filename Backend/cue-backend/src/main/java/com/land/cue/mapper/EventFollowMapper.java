package com.land.cue.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;

/** 演出关注使用 (user_id, event_id) 联合主键，单独声明这几个简单操作。 */
public interface EventFollowMapper {
    @Select("SELECT EXISTS(SELECT 1 FROM tb_event_follow WHERE user_id = #{userId} AND event_id = #{eventId})")
    boolean exists(@Param("userId") Long userId, @Param("eventId") Long eventId);

    @Insert("INSERT INTO tb_event_follow(user_id, event_id) VALUES(#{userId}, #{eventId})")
    int insert(@Param("userId") Long userId, @Param("eventId") Long eventId);

    @Delete("DELETE FROM tb_event_follow WHERE user_id = #{userId} AND event_id = #{eventId}")
    int delete(@Param("userId") Long userId, @Param("eventId") Long eventId);

    /** 批量补充当前用户的关注状态，避免列表中每场演出各查一次数据库。 */
    @Select("""
            <script>
            SELECT event_id FROM tb_event_follow
            WHERE user_id = #{userId} AND event_id IN
            <foreach collection="eventIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<Long> queryFollowedIds(@Param("userId") Long userId, @Param("eventIds") List<Long> eventIds);
}
