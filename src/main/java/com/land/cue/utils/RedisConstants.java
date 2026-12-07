package com.land.cue.utils;

public class RedisConstants {

    public static final String LOGIN_CODE_KEY = "cue:login:code:";
    public static final Long LOGIN_CODE_TTL = 2L; // 验证码有效期，分钟

    public static final String LOGIN_USER_KEY = "cue:login:token:";
    public static final Long LOGIN_USER_TTL = 30L; // token 空闲有效期，分钟

    public static final String USER_NICK_NAME_PREFIX = "Cue_";
}