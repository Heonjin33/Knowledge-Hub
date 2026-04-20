package org.example.knowledgehub.model.dto.user;

import lombok.Data;

import java.io.Serializable;

/**
 * 账号 + 密码登录请求
 */
@Data
public class AccountLoginRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 用户账号
     */
    private String userAccount;

    /**
     * 密码
     */
    private String userPassword;
}
