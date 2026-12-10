package com.land.cue.controller;

import com.land.cue.dto.EventDTO;
import com.land.cue.dto.Result;
import com.land.cue.dto.UserDTO;
import com.land.cue.dto.UserProfileUpdateDTO;
import com.land.cue.dto.UserProfileStatsDTO;
import com.land.cue.dto.UserProfileSummaryDTO;
import com.land.cue.mapper.UserProfileMapper;
import com.land.cue.service.UserService;
import com.land.cue.utils.UserHolder;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 个人中心只读接口；用户身份从登录态中获取。 */
@RestController
@RequestMapping("/v1/users/me")
public class UserProfileController {

    @Resource
    private UserProfileMapper userProfileMapper;

    @Resource
    private UserService userService;

    /** 返回个人中心用户资料及订单、关注、动态统计。 */
    @GetMapping("/summary")
    public Result<UserProfileSummaryDTO> summary() {
        UserDTO user = userService.queryCurrentUser().getData();
        UserProfileStatsDTO stats = userProfileMapper.queryStats(user.getId());

        UserProfileSummaryDTO summary = new UserProfileSummaryDTO();
        summary.setUser(user);
        summary.setOrderCount(stats == null ? 0L : stats.getOrderCount());
        summary.setFollowedEventCount(
                stats == null ? 0L : stats.getFollowedEventCount());
        summary.setPostCount(stats == null ? 0L : stats.getPostCount());

        return Result.ok(summary);
    }

    /** 返回当前用户关注的演出；limit 默认 12，最大 50。 */
    @GetMapping("/followed-events")
    public Result<List<EventDTO>> followedEvents(
            @RequestParam(value = "limit", defaultValue = "12") Integer limit) {

        if (limit == null || limit < 1 || limit > 50) {
            return Result.fail("limit 必须在 1 到 50 之间");
        }

        List<EventDTO> events = userProfileMapper.queryFollowedEvents(
                UserHolder.getUser().getId(), limit);
        return Result.ok(events, events.size());
    }

    /** 修改当前登录用户的昵称和头像，不接受客户端传入 userId。 */
    @PutMapping("/profile")
    public Result<UserDTO> updateProfile(
            @RequestHeader("authorization") String token,
            @Valid @RequestBody UserProfileUpdateDTO request) {
        return userService.updateProfile(
                token, request.getNickname(), request.getIcon());
    }
}
