package com.land.cue.controller;

import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.Result;
import com.land.cue.dto.ScrollResult;
import com.land.cue.entity.EventPost;
import com.land.cue.service.FeedService;
import com.land.cue.utils.CommunityConstants;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/** 这里只查询登录用户的关注 Feed，热门推荐使用独立的 /posts/hot 接口。 */
@RestController
@RequestMapping("/v1/community/feed")
public class FeedController {
    @Resource
    private FeedService feedService;

    /** 第一页不传 max，offset=0；下一页传上一页的 minTime、offset。 */
    @GetMapping
    public Result<ScrollResult<EventPost>> list(@RequestParam(required = false) Long max,
                                               @RequestParam(defaultValue = "0") int offset,
                                               @RequestParam(defaultValue = "10") int limit) {
        if (limit < 1 || limit > CommunityConstants.MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "limit 必须在 1～50 之间");
        }
        return feedService.queryFeed(max, offset, limit);
    }
}
