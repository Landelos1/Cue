package com.land.cue.controller;
import org.springframework.web.bind.annotation.GetMapping;
import com.land.cue.dto.LoginFormDTO;
import com.land.cue.dto.Result;
import com.land.cue.dto.UserDTO;
import com.land.cue.service.UserService;
import com.land.cue.utils.UserHolder;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 用户相关接口
 */
@RestController
@RequestMapping("/user")
public class UserController {

    @Resource
    private UserService userService;

    /**
     * 校验手机号，发送验证码
     * @param phone
     * @return
     */
    @PostMapping("/code")
    public Result<Void> sendCode(@RequestParam("phone") String phone) {
        return userService.sendCode(phone);
    }

    /**
     * 手机号和验证码登录；成功后返回登录 token。
     */
    @PostMapping("/login")
    public Result<String> login(@RequestBody LoginFormDTO loginForm) {
        return userService.login(loginForm);
    }

    /** 删除当前登录 token，完成登出。 */
    @PostMapping("/logout")
    public Result<Void> logout(
            @RequestHeader("authorization") String token) {
        return userService.logout(token);
    }

    /**
     * 返回当前登录用户；用户信息由 RefreshTokenInterceptor 放入 ThreadLocal。
     */
    @GetMapping("/me")
    public Result<UserDTO> me() {
        return Result.ok(UserHolder.getUser());
    }
}
