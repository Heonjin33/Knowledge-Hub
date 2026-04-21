package org.example.knowledgehub.model.dto.user;

import lombok.Data;

@Data
public class UserUpdateProfileRequest {

    /**
     * 用户昵称
     */
    private String nickname;

    /**
     * 用户手机号
     */
    private String phone;

    /**
     * 用户头像 URL
     */
    private String avatar;

    /**
     * 设置用户性别
     */
    private Integer gender;

    private static final long serialVersionUID = 1L;
}
