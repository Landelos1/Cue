package com.land.cue.entity;

import com.baomidou.mybatisplus.annotation.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 社区动态；展示字段在原实体上补充，不另建相同结构的 DTO。 */
@Data
@TableName("tb_event_post")
public class EventPost {
    @TableId(type = IdType.AUTO)
    private Long id; // 动态 ID
    private Long userId; // 作者，从登录态取得
    private Long eventId; // 可选关联演出
    @NotBlank(message = "动态内容不能为空")
    @Size(max = 2000, message = "动态内容最多 2000 字")
    private String content;
    private Integer likeCount;
    private Integer commentCount;
    private Integer status; // 0 正常，1 隐藏，2 删除
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private String nickname; // 作者昵称，不返回手机号、密码
    @TableField(exist = false)
    private String icon; // 作者头像
    @TableField(exist = false)
    private String eventTitle; // 关联演出名称
    @TableField(exist = false)
    private Boolean likedByMe; // 当前用户是否点赞
    @TableField(exist = false)
    private Boolean followedByMe; // 当前用户是否关注作者
    @TableField(exist = false)
    @Size(max = 9, message = "一条动态最多上传 9 张图片")
    private List<String> mediaUrls; // 动态图片地址，不直接保存到动态表
}
