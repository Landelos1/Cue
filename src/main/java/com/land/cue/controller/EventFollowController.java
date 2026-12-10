package com.land.cue.controller;

import com.land.cue.dto.Result;
import com.land.cue.service.EventFollowService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/** 演出关注独立于演出详情查询，当前用户由登录态取得。 */
@RestController
@RequestMapping("/v1/events/{eventId}/follow")
public class EventFollowController {
    @Resource
    private EventFollowService followService;

    /** 关注演出；重复 PUT 不重复创建关系，只返回操作结果。 */
    @PutMapping
    public Result<Void> follow(@PathVariable Long eventId) {
        return followService.follow(eventId, true);
    }

    /** 取消关注；重复 DELETE 不重复扣减热度。 */
    @DeleteMapping
    public Result<Void> unfollow(@PathVariable Long eventId) {
        return followService.follow(eventId, false);
    }

    /** 查询当前用户是否关注这场演出。 */
    @GetMapping
    public Result<Boolean> status(@PathVariable Long eventId) {
        return followService.isFollow(eventId);
    }
}
