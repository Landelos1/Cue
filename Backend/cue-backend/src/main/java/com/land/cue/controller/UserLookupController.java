package com.land.cue.controller;

import com.land.cue.dto.Result;
import com.land.cue.dto.TicketHolderDTO;
import com.land.cue.service.UserService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 为购票页面提供已注册持票人的精确手机号查询。 */
@RestController
@RequestMapping("/v1/users")
public class UserLookupController {

    @Resource
    private UserService userService;

    /** 仅登录用户可查找；响应只含用户 ID、昵称、头像和脱敏手机号。 */
    @GetMapping("/ticket-holder")
    public Result<TicketHolderDTO> lookupTicketHolder(
            @RequestParam("phone") String phone) {
        return userService.lookupTicketHolder(phone);
    }
}
