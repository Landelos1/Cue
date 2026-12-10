package com.land.cue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.cue.entity.EventPostMedia;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 动态图片数据访问接口。 */
public interface EventPostMediaMapper extends BaseMapper<EventPostMedia> {

    /** 一次查询多条动态的图片，避免循环查库。 */
    List<EventPostMedia> queryByPostIds(@Param("postIds") List<Long> postIds);
}
