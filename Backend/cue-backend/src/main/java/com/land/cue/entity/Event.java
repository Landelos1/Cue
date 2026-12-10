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
 * 演出实体，对应数据库中的 tb_event 表。
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("tb_event")
public class Event implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 演出主键 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 演出分类 ID */
    @TableField("category_id")
    private Long categoryId;

    /** 演出名称 */
    private String title;

    /** 副标题或艺人信息 */
    private String subtitle;

    /** 演出介绍 */
    private String description;

    /** 封面图片地址 */
    @TableField("cover_url")
    private String coverUrl;

    /** 主办方 */
    private String organizer;

    /** 状态码，对应 EventStatusConstants 中的状态定义 */
    private Integer status;

    /** 创建时间 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /** 修改时间 */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
