package com.land.cue.dto;

import lombok.Data;

/**
 * 手机验证码登录参数。
 */
@Data
public class LoginFormDTO {

    private String phone; // 手机号

    private String code; // 手机验证码
}