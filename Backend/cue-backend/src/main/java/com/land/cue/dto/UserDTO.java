package com.land.cue.dto;

import lombok.Data;

/**
 * 安全的用户信息，不包含密码等敏感字段。
 */
@Data
public class UserDTO {

    private Long id; // 用户 ID

    private String phone; // 手机号

    private String nickName; // 昵称

    private String icon; // 头像
}