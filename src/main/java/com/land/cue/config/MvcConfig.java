package com.land.cue.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.land.cue.utils.LoginInterceptor;
import com.land.cue.utils.RefreshTokenInterceptor;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册登录状态相关拦截器。
 */
@Configuration
public class MvcConfig implements WebMvcConfigurer {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private ObjectMapper objectMapper;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {

        // 所有请求先尝试从 Redis 恢复用户；公开接口没有 token 也能通过
        registry.addInterceptor(
                        new RefreshTokenInterceptor(stringRedisTemplate))
                .addPathPatterns("/**")
                .order(0);

        // 只有当前确实要求登录的接口才做登录校验
        registry.addInterceptor(new LoginInterceptor(objectMapper))
                .addPathPatterns(
                        "/user/me",
                        "/user/logout",
                        "/v1/users/me/**",
                        "/v1/users/ticket-holder",
                        "/v1/orders/**",
                        "/v1/follows/**",
                        "/v1/events/*/follow",
                        "/v1/community/feed",
                        "/upload/**"
                )
                .order(1);
    }
}
