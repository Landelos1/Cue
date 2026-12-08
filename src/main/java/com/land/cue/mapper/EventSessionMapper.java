package com.land.cue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.cue.dto.EventSessionDTO;
import com.land.cue.entity.EventSession;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 演出场次数据访问接口。 */
public interface EventSessionMapper extends BaseMapper<EventSession> {

    /** 查询场次及其场馆展示字段，并按开场时间升序排列。 */
    List<EventSessionDTO> queryByEventId(
            @Param("eventId") Long eventId,
            @Param("draftStatus") Integer draftStatus);

    /**
     * 扣减场次可售库存。
     * @param sessionId
     * @param quantity
     * @return
     */
    int decreaseStock(
            @Param("sessionId") Long sessionId,
            @Param("quantity") int quantity);

    /** 恢复已取消订单释放的库存，不能超过场次总库存。 */
    int increaseStock(
            @Param("sessionId") Long sessionId,
            @Param("quantity") int quantity);
}
