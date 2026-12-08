package com.land.cue.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.EventDTO;
import com.land.cue.dto.EventSessionDTO;
import com.land.cue.dto.Result;
import com.land.cue.entity.Event;
import com.land.cue.mapper.EventMapper;
import com.land.cue.mapper.EventSessionMapper;
import com.land.cue.service.EventService;
import com.land.cue.utils.EventStatusConstants;
import jakarta.annotation.Resource;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 演出查询接口。当前只处理参数校验和查询调用，复杂业务再下沉到 Service。
 */
@RestController
@RequestMapping("/v1/events")
public class EventController {

    @Resource
    private EventMapper eventMapper;

    @Resource
    private EventSessionMapper eventSessionMapper;

    @Resource
    private EventService eventService;

    /**
     * 根据城市、分类和关键词查询演出，并支持最近开场或关注热度排序。
     */
    @GetMapping
    public Result<List<EventDTO>> queryEvents(
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "sort", defaultValue = "near") String sort,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "limit", defaultValue = "20") Integer limit) {

        checkLimit(limit);
        checkSort(sort);

        // "全部"代表不按城市或分类筛选；清理空格后交给 Mapper 查询。
        city = normalizeFilter(city);
        category = normalizeFilter(category);
        keyword = normalizeFilter(keyword);

        Page<EventDTO> page = new Page<>(1, limit);
        List<EventDTO> events = eventMapper.queryEventPage(
                page, city, category, keyword, sort, null,
                EventStatusConstants.ON_SALE, EventStatusConstants.DRAFT);

        return Result.ok(events, page.getTotal());
    }

    /**
     * 查询指定周期的演出关注热度榜。
     */
    @GetMapping("/hot")
    public Result<List<EventDTO>> queryHotEvents(
            @RequestParam(value = "city", required = false) String city,
            @RequestParam(value = "period", defaultValue = "week") String period,
            @RequestParam(value = "limit", defaultValue = "20") Integer limit) {

        checkLimit(limit);
        LocalDateTime heatSince = getPeriodStart(period);
        city = normalizeFilter(city);

        Page<EventDTO> page = new Page<>(1, limit);
        List<EventDTO> events = eventMapper.queryEventPage(
                page, city, null, null, "hot", heatSince,
                EventStatusConstants.ON_SALE, EventStatusConstants.DRAFT);

        return Result.ok(events, page.getTotal());
    }

    /** 查询单场演出的展示信息；演出表没有的分类、城市等字段由联表结果补齐。 */
    @GetMapping("/{eventId}")
    public Result<EventDTO> queryEventById(@PathVariable("eventId") Long eventId) {
//        EventDTO event = eventMapper.queryEventById(
//                eventId, null, null,
//                EventStatusConstants.ON_SALE, EventStatusConstants.DRAFT);
//        if (event == null) {
//            throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
//        }
        return eventService.queryEventById(eventId);
    }

    /** 查询演出场次；场次结果包含场馆实体中额外提供的名称和城市。 */
    @GetMapping("/{eventId}/sessions")
    public Result<List<EventSessionDTO>> queryEventSessions(@PathVariable("eventId") Long eventId) {

        Event event = eventMapper.selectById(eventId);
        if (event == null || event.getStatus() == EventStatusConstants.DRAFT) {
            throw new BusinessException(ErrorCode.EVENT_NOT_FOUND);
        }

        List<EventSessionDTO> sessions = eventSessionMapper.queryByEventId(
                eventId, EventStatusConstants.DRAFT);
        return Result.ok(sessions);
    }

    /** 校验列表条数，限制单次查询规模。 */
    private void checkLimit(Integer limit) {
        if (limit == null || limit < 1 || limit > 50) {
            throw new BusinessException(
                    ErrorCode.INVALID_REQUEST, "limit 必须在 1 到 50 之间");
        }
    }

    /** 校验演出列表支持的排序方式。 */
    private void checkSort(String sort) {
        if (!"near".equals(sort) && !"hot".equals(sort)) {
            throw new BusinessException(
                    ErrorCode.INVALID_REQUEST, "sort 只能是 near 或 hot");
        }
    }

    /** 计算热度统计周期的起始时间。 */
    private LocalDateTime getPeriodStart(String period) {
        LocalDateTime now = LocalDateTime.now();
        return switch (period) {
            case "day" -> now.toLocalDate().atStartOfDay();
            case "week" -> now.minusWeeks(1);
            case "month" -> now.minusMonths(1);
            default -> throw new BusinessException(
                    ErrorCode.INVALID_REQUEST,
                    "period 只能是 day、week 或 month");
        };
    }

    /** 去掉筛选参数首尾空格，并把空串和“全部”统一成不筛选。 */
    private String normalizeFilter(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        return "全部".equals(normalized) ? null : normalized;
    }
}
