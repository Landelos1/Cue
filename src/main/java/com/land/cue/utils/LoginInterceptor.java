package com.land.cue.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.land.cue.dto.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 校验当前请求是否已经登录。
 */
public class LoginInterceptor implements HandlerInterceptor {

    private final ObjectMapper objectMapper;

    public LoginInterceptor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) throws Exception {

        if (UserHolder.getUser() != null) {
            return true; // 已登录，放行
        }

        // 未登录时返回统一格式，并设置正确的 HTTP 状态码
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(
                response.getWriter(),
                Result.fail("请先登录")
        );

        return false;
    }
}