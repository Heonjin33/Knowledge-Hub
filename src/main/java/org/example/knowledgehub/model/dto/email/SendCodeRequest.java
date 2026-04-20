package org.example.knowledgehub.model.dto.email;

import lombok.Data;

import java.io.Serializable;

/**
 * 发送邮箱验证码请求
 */
@Data
public class SendCodeRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 目标邮箱
     */
    private String email;

    /**
     * 验证码类型：register / login / bind
     */
    private String type;
}
