package com.land.cue.controller;

import com.land.cue.dto.Result;
import com.land.cue.dto.TicketOrderDTO;
import com.land.cue.mapper.TicketOrderMapper;
import com.land.cue.utils.UserHolder;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 个人票夹订单查询接口。 */
@RestController
@RequestMapping("/v1/orders")
public class TicketOrderController {

    @Resource
    private TicketOrderMapper ticketOrderMapper;

    /** 返回当前用户作为买家或持票人的订单，默认最多 50 条。 */
    @GetMapping
    public Result<List<TicketOrderDTO>> list(
            @RequestParam(value = "limit", defaultValue = "50") Integer limit) {

        if (limit == null || limit < 1 || limit > 50) {
            return Result.fail("limit 必须在 1 到 50 之间");
        }

        List<TicketOrderDTO> orders = ticketOrderMapper.queryOrderList(
                UserHolder.getUser().getId(), limit);
        return Result.ok(orders, orders.size());
    }
}
