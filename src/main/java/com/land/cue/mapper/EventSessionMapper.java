package com.land.cue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.cue.dto.EventSessionDTO;
import com.land.cue.entity.EventSession;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 演出场次数据访问接口。 */
public interface EventSessionMapper extends BaseMapper<EventSession> {

    /** 查询场次及其场馆展示字段，并按开场时间升序排列。 */
    List<EventSessionDTO> queryByEventId(
            @Param("eventId") Long eventId,
            @Param("draftStatus") Integer draftStatus);
}
