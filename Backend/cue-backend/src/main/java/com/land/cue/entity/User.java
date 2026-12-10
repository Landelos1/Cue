package com.land.cue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户实体，对应 tb_user 表。
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("tb_user")
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id; // 用户主键

    private String phone; // 手机号

    private String password; // 密码；验证码登录时为空，不能返回给前端

    private String nickName; // 用户昵称

    private String icon; // 头像地址

    private LocalDateTime createTime; // 创建时间，对应 create_time

    private LocalDateTime updateTime; // 修改时间，对应 update_time
}