package com.land.cue.mapper;

import com.land.cue.dto.EventDTO;
import com.land.cue.dto.UserProfileStatsDTO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 个人中心的聚合查询；这些查询结果不对应单独的数据库实体。 */
public interface UserProfileMapper {

    /** 查询个人中心需要的三个统计数字。 */
    UserProfileStatsDTO queryStats(@Param("userId") Long userId);

    /** 查询用户关注的演出，并组合分类、场馆和场次展示字段。 */
    List<EventDTO> queryFollowedEvents(
            @Param("userId") Long userId,
            @Param("limit") Integer limit);
}
