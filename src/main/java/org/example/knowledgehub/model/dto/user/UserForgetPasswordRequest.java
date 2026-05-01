package org.example.knowledgehub.model.dto.user;

import lombok.Data;

import java.io.Serializable;

/**
 * 找回密码请求
 */
@Data
public class UserForgetPasswordRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 新密码
     */
    private String newPassword;

    /**
     * 确认新密码
     */
    private String confirmNewPassword;

    /**
     * 邮箱验证码
     */
    private String code;
}
