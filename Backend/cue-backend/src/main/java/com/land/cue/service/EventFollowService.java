package com.land.cue.service;

import com.land.cue.dto.EventDTO;
import com.land.cue.dto.Result;

import java.util.List;

public interface EventFollowService {
    Result<Void> follow(Long eventId, boolean follow);

    Result<Boolean> isFollow(Long eventId);

    /** 在公共缓存读取完成后补充个人状态，不能把个人状态写进公共缓存。 */
    void fillFollowStatus(List<EventDTO> events);
}
