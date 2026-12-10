package com.land.cue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 社区动态图片，对应 tb_event_post_media 表。
 */
@Data
@TableName("tb_event_post_media")
public class EventPostMedia {

    @TableId(type = IdType.AUTO)
    private Long id; // 图片记录 ID

    private Long postId; // 所属动态 ID

    private String mediaUrl; // OSS 图片地址

    private Integer sortOrder; // 动态中的图片顺序，从 0 开始

    private LocalDateTime createdAt; // 创建时间
}
