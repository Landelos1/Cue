package com.land.cue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.cue.entity.EventPostMedia;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 动态图片数据访问接口。 */
public interface EventPostMediaMapper extends BaseMapper<EventPostMedia> {

    /** 删除动态时只清理数据库中的图片地址，OSS 文件按项目策略保留。 */
    @Delete("DELETE FROM tb_event_post_media WHERE post_id = #{postId}")
    int deleteByPostId(@Param("postId") Long postId);

    /** 一次查询多条动态的图片，避免循环查库。 */
    List<EventPostMedia> queryByPostIds(@Param("postIds") List<Long> postIds);
}
