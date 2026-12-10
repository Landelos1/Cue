package com.land.cue.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户关注关系，与 HMDP 中的 tb_follow 含义相同。 */
@Data
@TableName("tb_follow")
public class Follow {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId; // 粉丝
    private Long followUserId; // 被关注的作者
    private LocalDateTime createTime;
}
