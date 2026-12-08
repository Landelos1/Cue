package com.land.cue.service;

import com.land.cue.dto.CreateOrderDTO;
import com.land.cue.dto.Result;
import com.land.cue.dto.TicketOrderDTO;

public interface TicketOrderService {

    /** 创建订单，只返回订单号；订单详情由单独的查询接口读取。 */
    Result<String> createOrder(Long buyerUserId, CreateOrderDTO request);

    /** 开发阶段模拟支付：点击后将待支付订单标记为已支付。 */
    Result<TicketOrderDTO> mockPayment(Long buyerUserId, String orderNo);

    /** 取消当前买家的待支付订单，并释放该订单占用的场次库存。 */
    Result<TicketOrderDTO> cancelOrder(Long buyerUserId, String orderNo);
}
