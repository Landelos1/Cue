package com.land.cue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.cue.entity.EventPost;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface EventPostMapper extends BaseMapper<EventPost> {
    /** 热门动态，作者和演出展示信息一次联表查询。 */
    List<EventPost> queryHotPosts(Page<EventPost> page, @Param("viewerId") Long viewerId);

    /** 按传入 ID 顺序返回动态；关注 Feed 同时过滤已取关作者和已删除动态。 */
    List<EventPost> queryByIds(@Param("ids") List<Long> ids,
                             @Param("viewerId") Long viewerId,
                             @Param("followingOnly") boolean followingOnly);
}
