package org.example.knowledgehub.model.dto.user;

import lombok.Data;

import java.io.Serializable;

/**
 * 邮箱 + 验证码登录请求
 */
@Data
public class EmailLoginRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 邮箱地址
     */
    private String email;

    /**
     * 验证码
     */
    private String code;
}
