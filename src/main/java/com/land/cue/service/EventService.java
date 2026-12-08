package com.land.cue.service;


import com.land.cue.dto.EventDTO;
import com.land.cue.dto.Result;

public interface EventService {

    Result<EventDTO> queryEventById(Long eventId);
}
