package com.land.cue.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.land.cue.dto.CreateOrderDTO;
import com.land.cue.dto.Result;
import com.land.cue.dto.TicketOrderDTO;
import com.land.cue.entity.TicketOrder;

import java.util.List;

public interface TicketOrderService extends IService<TicketOrder> {

    /** 预占资源并提交异步任务，只返回订单号，不代表已经落库。 */
    Result<String> createOrder(Long buyerUserId, String idempotencyKey, CreateOrderDTO request);

    /** 后台线程通过 Spring 代理调用，在独立事务内保存订单和门票。 */
    void saveOrder(TicketOrder order, List<Long> holderUserIds, int purchaseLimit);

    /** 开发阶段模拟支付：点击后将待支付订单标记为已支付。 */
    Result<TicketOrderDTO> mockPayment(Long buyerUserId, String orderNo);

    /** 取消当前买家的待支付订单，并释放该订单占用的场次库存。 */
    Result<TicketOrderDTO> cancelOrder(Long buyerUserId, String orderNo);

    /** 定时任务调用：锁定订单后再次检查期限，只关闭已超时的待支付订单。 */
    void closeExpiredOrder(String orderNo);
}
