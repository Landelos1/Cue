package com.land.cue.service;

import com.land.cue.dto.LoginFormDTO;
import com.land.cue.dto.Result;
import com.land.cue.dto.TicketHolderDTO;
import com.land.cue.dto.UserDTO;

public interface UserService{
    Result<Void> sendCode(String phone);

    Result<String> login(LoginFormDTO loginForm);

    Result<Void> logout(String token);

    /** 查询当前用户资料；缓存未命中时从数据库读取并回填。 */
    Result<UserDTO> queryCurrentUser();

    /** 更新资料后删除资料缓存，不直接更新缓存。 */
    Result<UserDTO> updateProfile(String token, String nickname, String icon);

    /** 登录用户通过完整手机号查找已注册持票人。 */
    Result<TicketHolderDTO> lookupTicketHolder(String phone);
}
