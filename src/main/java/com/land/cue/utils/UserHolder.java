package com.land.cue.utils;

import com.land.cue.dto.UserDTO;
import com.land.cue.common.enums.ErrorCode;
import com.land.cue.common.exception.BusinessException;

public class UserHolder {

    private static final ThreadLocal<UserDTO> tl = new ThreadLocal<>();

    public static void saveUser(UserDTO user) {
        tl.set(user);
    }

    public static UserDTO getUser() {
        return tl.get();
    }

    /** 需要登录的业务获取用户 ID；公开查询仍可使用 getUser() 判断是否登录。 */
    public static Long getUserId() {
        UserDTO user = getUser();
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return user.getId();
    }

    public static void removeUser() {
        tl.remove();
    }
}
