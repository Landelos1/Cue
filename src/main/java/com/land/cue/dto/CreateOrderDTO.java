package com.land.cue.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 下单请求DTO
 */
@Data
public class CreateOrderDTO {

    @NotNull(message = "场次 ID 不能为空")
    @Positive(message = "场次 ID 必须大于 0")
    private Long sessionId; // 购买哪个场次

    @NotEmpty(message = "至少要填写一位持票人")
    @Size(max = 3, message = "一次最多购买 3 张")
    private List<@NotNull @Positive Long> holderUserIds; // 每张票对应一位用户
}