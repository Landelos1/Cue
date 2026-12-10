package com.land.cue.entity;

import com.baomidou.mybatisplus.annotation.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/** 动态评论；parentId 为空代表一级评论，否则表示回复该评论。 */
@Data
@TableName("tb_event_post_comment")
public class EventPostComment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long postId;
    private Long userId; // 评论作者，从登录态取得
    private Long parentId;
    @NotBlank(message = "评论内容不能为空")
    @Size(max = 600, message = "评论最多 600 字")
    private String content;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private String nickname;
    @TableField(exist = false)
    private String icon;
}
