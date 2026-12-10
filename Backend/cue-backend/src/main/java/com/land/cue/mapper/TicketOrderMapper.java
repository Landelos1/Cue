package com.land.cue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.cue.dto.TicketOrderDTO;
import com.land.cue.entity.TicketOrder;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 订单和门票的只读查询接口。 */
public interface TicketOrderMapper extends BaseMapper<TicketOrder> {

    /** 查询当前用户作为买家或持票人可查看的订单。 */
    List<TicketOrderDTO> queryOrderList(
            @Param("userId") Long userId,
            @Param("limit") Integer limit);

    /** 按订单号查询当前用户有权查看的订单详情。 */
    TicketOrderDTO queryOrderByOrderNo(
            @Param("userId") Long userId,
            @Param("orderNo") String orderNo);
}
