package com.land.cue.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.land.cue.dto.Result;
import com.land.cue.entity.EventPost;

import java.util.List;

public interface EventPostService extends IService<EventPost> {
    Result<List<EventPost>> queryHotPosts(int current, int limit);
    Result<EventPost> queryPost(Long postId);
    Result<Long> publish(EventPost request);
    Result<Void> deletePost(Long postId);
    Result<Void> likePost(Long postId, boolean like);
    List<EventPost> queryPostsByIds(List<Long> ids, boolean followingOnly);
}
