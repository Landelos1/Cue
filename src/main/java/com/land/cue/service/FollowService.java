package com.land.cue.service;

import com.land.cue.dto.Result;

public interface FollowService {
    Result<Void> follow(Long followUserId, boolean follow);
    Result<Boolean> isFollow(Long followUserId);
}
