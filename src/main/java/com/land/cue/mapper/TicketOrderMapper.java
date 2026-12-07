package com.land.cue.mapper;

import com.land.cue.dto.TicketOrderDTO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 订单和门票的只读查询接口。 */
public interface TicketOrderMapper {

    /** 查询当前用户作为买家或持票人可查看的订单。 */
    List<TicketOrderDTO> queryOrderList(
            @Param("userId") Long userId,
            @Param("limit") Integer limit);
}
