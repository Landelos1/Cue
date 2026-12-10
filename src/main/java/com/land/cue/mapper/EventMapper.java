package com.land.cue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.cue.dto.EventDTO;
import com.land.cue.entity.Event;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 演出表数据访问接口；基础单表操作由 BaseMapper 提供，联表查询单独声明。
 */
public interface EventMapper extends BaseMapper<Event> {

    /** 使用逻辑外键，修改演出分类前由业务层确认分类存在。 */
    @Select("SELECT EXISTS(SELECT 1 FROM tb_event_category WHERE id = #{categoryId})")
    boolean categoryExists(@Param("categoryId") Long categoryId);

    /** 有场次、关注或关联动态时，不能直接删除演出，避免产生孤立数据。 */
    @Select("""
            SELECT EXISTS(SELECT 1 FROM tb_event_session WHERE event_id = #{eventId})
                OR EXISTS(SELECT 1 FROM tb_event_follow WHERE event_id = #{eventId})
                OR EXISTS(SELECT 1 FROM tb_event_post WHERE event_id = #{eventId})
            """)
    boolean hasRelatedData(@Param("eventId") Long eventId);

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

    /** 榜单缓存未命中时，聚合指定周期的关注数，不查询正文和场馆等展示信息。 */
    List<EventDTO> queryHeatScores(@Param("heatSince") LocalDateTime heatSince);

    /** 按 Redis 顺序批量查展示信息；先筛选城市，再限制返回条数。 */
    List<EventDTO> queryRankedEvents(@Param("ids") List<Long> ids,
                                   @Param("city") String city,
                                   @Param("limit") int limit,
                                   @Param("onSaleStatus") Integer onSaleStatus);
}
