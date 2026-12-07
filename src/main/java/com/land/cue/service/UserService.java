package com.land.cue.service;

import com.land.cue.dto.LoginFormDTO;
import com.land.cue.dto.Result;
import com.land.cue.dto.UserDTO;

public interface UserService{
    Result<Void> sendCode(String phone);

    Result<String> login(LoginFormDTO loginForm);

    Result<Void> logout(String token);

    Result<UserDTO> updateProfile(String token, String nickname);
}
