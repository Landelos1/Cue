package com.land.cue.utils;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.land.cue.dto.UserDTO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 从 Redis 恢复登录用户到当前请求线程，并刷新 token 有效期。
 */
public class RefreshTokenInterceptor implements HandlerInterceptor {

    private final StringRedisTemplate stringRedisTemplate;

    public RefreshTokenInterceptor(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) {

        // 先清理线程中的旧用户，避免线程复用时串用户
        UserHolder.removeUser();

        // 前端在 authorization 请求头中传原始 token，不带 Bearer 前缀
        String token = request.getHeader("authorization");
        if (StrUtil.isBlank(token)) {
            return true; // 无 token 时放行；登录拦截器再判断该接口是否要求登录
        }

        // 根据 token 读取 Redis 中的用户 Hash
        String tokenKey = RedisConstants.LOGIN_USER_KEY + token;
        Map<Object, Object> userMap =
                stringRedisTemplate.opsForHash().entries(tokenKey);

        if (userMap.isEmpty()) {
            return true; // token 不存在或已过期，留给登录拦截器处理
        }

        // Redis Hash 转成安全的用户 DTO，放到当前请求线程
        UserDTO userDTO = BeanUtil.fillBeanWithMap(
                userMap, new UserDTO(), false);
        UserHolder.saveUser(userDTO);

        // 滑动刷新：每次携带有效 token 的请求都会续期
        stringRedisTemplate.expire(
                tokenKey,
                RedisConstants.LOGIN_USER_TTL,
                TimeUnit.MINUTES
        );

        return true;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception ex) {

        // 请求结束后清理 ThreadLocal，防止线程池复用时残留用户
        UserHolder.removeUser();
    }
}