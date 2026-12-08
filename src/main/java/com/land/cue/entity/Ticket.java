package com.land.cue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 门票实体，对应 tb_ticket 表。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("tb_ticket")
public class Ticket {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id; // 门票数据库 ID

    @TableField("ticket_code")
    private String ticketCode; // 唯一票码，不直接返回给前端

    @TableField("order_id")
    private Long orderId; // 所属订单 ID

    @TableField("session_id")
    private Long sessionId; // 所属场次 ID

    @TableField("holder_user_id")
    private Long holderUserId; // 持票人用户 ID

    private Integer status; // 门票状态码

    @TableField("checked_in_at")
    private LocalDateTime checkedInAt; // 核验时间

    @TableField("checked_in_by")
    private Long checkedInBy; // 执行核验的工作人员 ID

    @TableField("created_at")
    private LocalDateTime createdAt; // 创建时间

    @TableField("updated_at")
    private LocalDateTime updatedAt; // 修改时间
}