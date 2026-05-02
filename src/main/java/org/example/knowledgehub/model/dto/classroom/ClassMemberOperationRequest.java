package org.example.knowledgehub.model.dto.classroom;

import lombok.Data;

import java.io.Serializable;

/**
 * 班级成员操作请求。
 * 用于移除学生、设置助教、取消助教等需要 classId + userId 的操作。
 */
@Data
public class ClassMemberOperationRequest implements Serializable {

    /**
     * 班级 ID。
     */
    private Long classId;

    /**
     * 被操作的用户 ID。
     */
    private Long userId;

    private static final long serialVersionUID = 1L;
}
