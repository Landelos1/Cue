package com.land.cue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 演出场次实体，对应 tb_event_session 表。
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("tb_event_session")
public class EventSession implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 场次主键 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 所属演出 ID */
    @TableField("event_id")
    private Long eventId;

    /** 举办场馆 ID */
    @TableField("venue_id")
    private Long venueId;

    /** 演出开始时间 */
    @TableField("start_time")
    private LocalDateTime startTime;

    /** 开售时间 */
    @TableField("sale_start_time")
    private LocalDateTime saleStartTime;

    /** 停售时间 */
    @TableField("sale_end_time")
    private LocalDateTime saleEndTime;

    /** 单张票价，单位分 */
    @TableField("ticket_price")
    private Long ticketPrice;

    /** 场次总票数 */
    @TableField("total_stock")
    private Integer totalStock;

    /** 数据库当前可售票数 */
    @TableField("available_stock")
    private Integer availableStock;

    /** 每个买家在本场次累计限购数 */
    @TableField("purchase_limit")
    private Integer purchaseLimit;

    /** 场次状态码，对应 EventStatusConstants 中的定义 */
    private Integer status;

    /** 创建时间 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /** 修改时间 */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
