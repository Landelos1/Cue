package com.land.cue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 修改当前用户资料的请求参数。 */
@Data
public class UserProfileUpdateDTO {

    @NotBlank(message = "昵称不能为空")
    @Size(max = 32, message = "昵称不能超过 32 个字符")
    private String nickname; // 新昵称

    @Size(max = 512, message = "头像地址不能超过 512 个字符")
    private String icon; // 新头像地址；不传时保留原头像
}
