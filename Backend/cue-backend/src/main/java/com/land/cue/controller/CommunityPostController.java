package com.land.cue.controller;

import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.Result;
import com.land.cue.entity.EventPost;
import com.land.cue.service.EventPostService;
import com.land.cue.utils.CommunityConstants;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 动态接口：查询、发布、删除、点赞分别对应独立请求。 */
@RestController
@RequestMapping("/v1/community/posts")
public class CommunityPostController {
    @Resource
    private EventPostService postService;

    /** 热门动态，允许匿名浏览；current 从 1 开始，limit 默认 10、最大 50。 */
    @GetMapping("/hot")
    public Result<List<EventPost>> hot(@RequestParam(defaultValue = "1") int current,
                                       @RequestParam(defaultValue = "10") int limit) {
        if (current < 1 || limit < 1 || limit > CommunityConstants.MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "页码必须大于 0，limit 必须在 1～50 之间");
        }
        return postService.queryHotPosts(current, limit);
    }

    /** 查询一条动态的详情；评论通过单独的评论查询接口加载。 */
    @GetMapping("/{postId}")
    public Result<EventPost> detail(@PathVariable Long postId) {
        return postService.queryPost(postId);
    }

    /** 登录后发布文字和图片动态，可关联演出；只返回动态 ID。 */
    @PostMapping
    public Result<Long> publish(@Valid @RequestBody EventPost post) {
        return postService.publish(post);
    }

    /** 作者删除自己的动态，采用软删除；重复删除不报错。 */
    @DeleteMapping("/{postId}")
    public Result<Void> delete(@PathVariable Long postId) {
        return postService.deletePost(postId);
    }

    /** 点赞；重复 PUT 仍只有一个点赞，不使用“再次请求自动取反”的接口。 */
    @PutMapping("/{postId}/like")
    public Result<Void> like(@PathVariable Long postId) {
        return postService.likePost(postId, true);
    }

    /** 取消点赞；重复 DELETE 不重复减点赞数。 */
    @DeleteMapping("/{postId}/like")
    public Result<Void> unlike(@PathVariable Long postId) {
        return postService.likePost(postId, false);
    }
}
