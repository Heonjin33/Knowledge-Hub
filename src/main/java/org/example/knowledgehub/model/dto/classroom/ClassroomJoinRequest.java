package org.example.knowledgehub.model.dto.classroom;

import lombok.Data;

import java.io.Serializable;

/**
 * 加入班级请求。
 */
@Data
public class ClassroomJoinRequest implements Serializable {

    /**
     * 班级码。
     */
    private String code;

    /**
     * 加入密码明文，用于和数据库中的哈希值进行 BCrypt 校验。
     */
    private String joinPassword;

    private static final long serialVersionUID = 1L;
}
