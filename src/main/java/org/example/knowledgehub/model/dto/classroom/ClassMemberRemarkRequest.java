package org.example.knowledgehub.model.dto.classroom;

import lombok.Data;

import java.io.Serializable;

/**
 * 老师修改学生备注请求。
 */
@Data
public class ClassMemberRemarkRequest implements Serializable {

    /**
     * 班级 ID。
     */
    private Long classId;

    /**
     * 被备注的用户 ID。
     */
    private Long userId;

    /**
     * 备注内容，空白字符串会被服务层统一转成 null。
     */
    private String remark;

    private static final long serialVersionUID = 1L;
}
