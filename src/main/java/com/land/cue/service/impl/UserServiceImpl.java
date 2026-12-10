package com.land.cue.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;
import com.land.cue.dto.LoginFormDTO;
import com.land.cue.dto.Result;
import com.land.cue.dto.TicketHolderDTO;
import com.land.cue.dto.UserDTO;
import com.land.cue.entity.User;
import com.land.cue.mapper.UserMapper;
import com.land.cue.service.UserService;
import com.land.cue.utils.RedisConstants;
import com.land.cue.utils.UserHolder;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * 发送验证码
     * @param phone
     * @return
     */
    @Override
    public Result<Void> sendCode(String phone) {
        // 校验手机号格式
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            return Result.fail("手机号格式错误");
        }

        // 生成六位验证码
        String code = String.format(
                Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));

        // 保存到 Redis，过期后验证码自动失效
        stringRedisTemplate.opsForValue().set(
                RedisConstants.LOGIN_CODE_KEY + phone,
                code,
                RedisConstants.LOGIN_CODE_TTL,
                TimeUnit.MINUTES
        );

        // 仅供本地开发调试，不发送短信
        log.debug("验证码：phone={}, code={}", phone, code);

        return Result.ok();
    }

    /**
     * 手机号和验证码登录；成功后返回登录 token。
     * @param loginForm
     * @return
     */
    @Override
    public Result<String> login(LoginFormDTO loginForm) {
        // 校验请求对象和手机号格式
        if (loginForm == null || loginForm.getPhone() == null
                || !loginForm.getPhone().matches("^1[3-9]\\d{9}$")) {
            return Result.fail("手机号格式错误");
        }

        String phone = loginForm.getPhone();

        // 从 Redis 读取验证码并进行校验
        String cacheCode = stringRedisTemplate.opsForValue()
                .get(RedisConstants.LOGIN_CODE_KEY + phone);
        if (cacheCode == null || !cacheCode.equals(loginForm.getCode())) {
            return Result.fail("验证码错误或已过期");
        }

        // 根据手机号查询用户；首次登录时自动注册
        User user = query().eq("phone", phone).one();
        if (user == null) {
            user = createUserWithPhone(phone);
        }

        // 只把安全的用户字段放入 DTO，避免把 password 存进登录信息
        UserDTO userDTO = BeanUtil.copyProperties(user, UserDTO.class);

        // 生成 token，作为后续请求识别登录用户的凭证
        String token = UUID.randomUUID().toString();

        // Redis Hash 的字段和值都用字符串，兼容 StringRedisTemplate
        Map<String, Object> userMap = BeanUtil.beanToMap(
                userDTO,
                new HashMap<>(),
                CopyOptions.create()
                        .setIgnoreNullValue(true)
                        .setFieldValueEditor((fieldName, fieldValue) ->
                                fieldValue == null ? null : fieldValue.toString())
        );

        // 保存用户登录信息，并设置 30 分钟空闲有效期
        String tokenKey = RedisConstants.LOGIN_USER_KEY + token;
        stringRedisTemplate.opsForHash().putAll(tokenKey, userMap);
        stringRedisTemplate.expire(
                tokenKey,
                RedisConstants.LOGIN_USER_TTL,
                TimeUnit.MINUTES
        );

        // 登录成功后删除验证码，使其不能重复使用
        stringRedisTemplate.delete(RedisConstants.LOGIN_CODE_KEY + phone);

        return Result.ok(token);
    }

    /**
     * 首次用手机号登录时创建用户，并设置默认昵称和空头像。
     */
    private User createUserWithPhone(String phone) {
        User user = new User();
        user.setPhone(phone);
        user.setNickName(
                RedisConstants.USER_NICK_NAME_PREFIX + RandomUtil.randomString(10)
        );
        user.setIcon("");

        save(user);
        return user;
    }

    /**
     * 登出时删除 Redis 中的 token Hash，使当前 token 立即失效。
     */
    @Override
    public Result<Void> logout(String token) {
        if (token == null || token.isBlank()) {
            return Result.fail("登录凭证不能为空");
        }

        stringRedisTemplate.delete(RedisConstants.LOGIN_USER_KEY + token);
        UserHolder.removeUser();
        return Result.ok();
    }

    /**
     * 查询当前用户资料：先查资料缓存，未命中时查数据库并回填。
     * 登录 token Hash 只负责恢复登录身份，不作为资料缓存使用。
     */
    @Override
    public Result<UserDTO> queryCurrentUser() {
        Long userId = UserHolder.getUserId();
        String key = RedisConstants.USER_PROFILE_KEY + userId;

        // 1. 先查用户资料缓存
        String userJson = stringRedisTemplate.opsForValue().get(key);
        if (StrUtil.isNotBlank(userJson)) {
            return Result.ok(JSONUtil.toBean(userJson, UserDTO.class));
        }

        // 2. 缓存未命中，从数据库读取最新资料
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }

        UserDTO userDTO = BeanUtil.copyProperties(user, UserDTO.class);

        // 3. 查询时回填资料缓存，后续查询直接从 Redis 返回
        stringRedisTemplate.opsForValue().set(
                key,
                JSONUtil.toJsonStr(userDTO),
                RedisConstants.USER_PROFILE_TTL,
                TimeUnit.MINUTES
        );
        return Result.ok(userDTO);
    }

    /**
     * 修改当前用户资料：更新数据库和登录 Token Hash，再删除资料缓存。
     * 下次查询资料时，缓存未命中会重新从数据库回填。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<UserDTO> updateProfile(String token, String nickname, String icon) {
        UserDTO currentUser = UserHolder.getUser();
        if (currentUser == null) {
            return Result.fail("请先登录");
        }
        if (token == null || token.isBlank()) {
            return Result.fail("登录凭证不能为空");
        }

        String normalizedNickname = nickname == null ? "" : nickname.trim();
        if (normalizedNickname.isEmpty()) {
            return Result.fail("昵称不能为空");
        }
        if (normalizedNickname.length() > 32) {
            return Result.fail("昵称不能超过 32 个字符");
        }

        // 先确认该 token 仍存在，避免无效登录态下更新数据库
        String tokenKey = RedisConstants.LOGIN_USER_KEY + token;
        Boolean tokenExists = stringRedisTemplate.hasKey(tokenKey);
        if (!Boolean.TRUE.equals(tokenExists)) {
            return Result.fail("登录状态已失效，请重新登录");
        }

        // 只更新资料列，不把客户端提交的用户 ID 当作身份依据
        User user = new User();
        user.setId(currentUser.getId());
        user.setNickName(normalizedNickname);
        if (icon != null) {
            user.setIcon(icon.trim());
        }
        boolean updated = updateById(user);
        if (!updated) {
            return Result.fail("用户不存在或昵称未更新");
        }

        // 数据库更新成功后，同步更新当前登录 Token Hash 中的资料字段
        stringRedisTemplate.opsForHash().put(tokenKey, "nickName", normalizedNickname);
        if (icon != null) {
            stringRedisTemplate.opsForHash().put(tokenKey, "icon", icon.trim());
        }

        // 删除独立的资料缓存；下次查询时再从数据库重新写入
        stringRedisTemplate.delete(RedisConstants.USER_PROFILE_KEY + currentUser.getId());

        // 保存接口直接返回本次提交结果，但不回填资料缓存
        UserDTO result = BeanUtil.copyProperties(currentUser, UserDTO.class);
        result.setNickName(normalizedNickname);
        if (icon != null) {
            result.setIcon(icon.trim());
        }
        return Result.ok(result);
    }

    /**
     * 按完整手机号查找已注册持票人；每个登录用户每分钟最多查询 20 次。
     */
    @Override
    public Result<TicketHolderDTO> lookupTicketHolder(String phone) {
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "请输入完整的 11 位手机号");
        }

        // 按登录用户限流，避免利用查询接口批量枚举注册账号。
        String limitKey = RedisConstants.USER_LOOKUP_LIMIT_KEY + UserHolder.getUserId();
        Long count = stringRedisTemplate.opsForValue().increment(limitKey);
        if (count != null && count == 1L) {
            stringRedisTemplate.expire(
                    limitKey,
                    RedisConstants.USER_LOOKUP_LIMIT_TTL_SECONDS,
                    TimeUnit.SECONDS);
        }
        if (count == null || count > RedisConstants.USER_LOOKUP_MAX_REQUESTS) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "查询过于频繁，请稍后再试");
        }

        // 只查询选择页面需要的字段，不加载密码等无关信息。
        User user = query()
                .select("id", "phone", "nick_name", "icon")
                .eq("phone", phone)
                .one();
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "未找到该手机号对应的已注册用户");
        }

        TicketHolderDTO holder = new TicketHolderDTO();
        holder.setUserId(user.getId());
        holder.setNickName(user.getNickName());
        holder.setIcon(user.getIcon());
        holder.setMaskedPhone(user.getPhone().substring(0, 3)
                + "****" + user.getPhone().substring(7));
        return Result.ok(holder);
    }
}
