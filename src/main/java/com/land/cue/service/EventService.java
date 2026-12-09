package com.land.cue.service;


import com.land.cue.dto.EventDTO;
import com.land.cue.dto.Result;
import com.land.cue.entity.Event;

public interface EventService {

    Result<EventDTO> queryEventById(Long eventId);

    /** 修改演出信息；数据库提交成功后删除缓存，不在修改时回填。 */
    Result<Void> updateEvent(Event event);

    /** 删除没有关联数据的演出；数据库提交成功后删除缓存。 */
    Result<Void> deleteEvent(Long eventId);
}
