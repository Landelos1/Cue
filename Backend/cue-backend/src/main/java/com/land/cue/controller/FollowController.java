package com.land.cue.controller;

import com.land.cue.dto.Result;
import com.land.cue.service.FollowService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/** 用户关注接口，当前用户从 UserHolder 取得，不接受客户端指定关注者。 */
@RestController
@RequestMapping("/v1/follows")
public class FollowController {
    @Resource
    private FollowService followService;

    /** 关注指定用户，重复请求不重复创建关注关系。 */
    @PutMapping("/{userId}")
    public Result<Void> follow(@PathVariable Long userId) {
        return followService.follow(userId, true);
    }

    /** 取消关注；历史收件箱 ID 保留，读取 Feed 时过滤已取关的作者。 */
    @DeleteMapping("/{userId}")
    public Result<Void> unfollow(@PathVariable Long userId) {
        return followService.follow(userId, false);
    }

    /** 查询当前用户是否关注指定用户。 */
    @GetMapping("/{userId}/status")
    public Result<Boolean> status(@PathVariable Long userId) {
        return followService.isFollow(userId);
    }
}
