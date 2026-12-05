package com.land.cue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.cue.dto.EventDTO;
import com.land.cue.entity.Event;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 演出表数据访问接口；基础单表操作由 BaseMapper 提供，联表查询单独声明。
 */
public interface EventMapper extends BaseMapper<Event> {

    /** 分页查询演出展示信息，可按城市、分类、关键词、时间和热度筛选排序。 */
    List<EventDTO> queryEventPage(
            Page<EventDTO> page,
            @Param("city") String city,
            @Param("category") String category,
            @Param("keyword") String keyword,
            @Param("sort") String sort,
            @Param("heatSince") LocalDateTime heatSince,
            @Param("onSaleStatus") Integer onSaleStatus,
            @Param("draftStatus") Integer draftStatus);

    /** 查询单场演出的详情展示信息。 */
    EventDTO queryEventById(
            @Param("eventId") Long eventId,
            @Param("city") String city,
            @Param("heatSince") LocalDateTime heatSince,
            @Param("onSaleStatus") Integer onSaleStatus,
            @Param("draftStatus") Integer draftStatus);
}
