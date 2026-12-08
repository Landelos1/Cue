package com.land.cue.controller;

import com.land.cue.dto.CreateOrderDTO;
import com.land.cue.dto.Result;
import com.land.cue.dto.TicketOrderDTO;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.mapper.TicketOrderMapper;
import com.land.cue.service.TicketOrderService;
import com.land.cue.utils.UserHolder;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 个人票夹订单查询接口。 */
@RestController
@RequestMapping("/v1/orders")
public class TicketOrderController {

    @Resource
    private TicketOrderMapper ticketOrderMapper;

    @Resource
    private TicketOrderService ticketOrderService;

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

    /** 查询单笔订单；买家可看整单，持票人只能看自己的票项。 */
    @GetMapping("/{orderNo}")
    public Result<TicketOrderDTO> detail(
            @PathVariable("orderNo") String orderNo) {

        TicketOrderDTO order = ticketOrderMapper.queryOrderByOrderNo(
                UserHolder.getUser().getId(), orderNo);
        if (order == null) {
            throw new BusinessException(
                    ErrorCode.NOT_FOUND, "订单不存在或无权查看");
        }
        return Result.ok(order);
    }

    /**
     * 创建待支付订单
     * @param request
     * @return
     */
    @PostMapping
    public Result<String> create(
            @Valid @RequestBody CreateOrderDTO request) {

        return ticketOrderService.createOrder(
                UserHolder.getUser().getId(),
                request
        );
    }

    /** 点击模拟支付即确认支付成功；不接入真实支付渠道。 */
    @PostMapping("/{orderNo}/mock-payment")
    public Result<TicketOrderDTO> mockPayment(
            @PathVariable("orderNo") String orderNo) {
        return ticketOrderService.mockPayment(
                UserHolder.getUser().getId(), orderNo);
    }

    /** 取消待支付订单，并恢复对应场次库存。 */
    @PostMapping("/{orderNo}/cancel")
    public Result<TicketOrderDTO> cancel(
            @PathVariable("orderNo") String orderNo) {
        return ticketOrderService.cancelOrder(
                UserHolder.getUser().getId(), orderNo);
    }
}
