package org.example.knowledgehub.model.dto.user;

import lombok.Data;

@Data
public class UserUpdatePasswordRequest {

    /**
     * 用户原密码
     */
    private String oldPassword;

    /**
     * 用户新密码
     */
    private String newPassword;

    /**
     * 用户确认新密码
     */
    private String confirmNewPassword;

    /**
     * 邮箱验证码
     */
    private String code;

    private static final long serialVersionUID = 1L;
}
