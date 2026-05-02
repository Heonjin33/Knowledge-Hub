package org.example.knowledgehub.model.dto.classroom;

import lombok.Data;

import java.io.Serializable;

/**
 * 仅包含班级 ID 的通用请求。
 */
@Data
public class ClassroomIdRequest implements Serializable {

    /**
     * 班级 ID。
     */
    private Long classId;

    private static final long serialVersionUID = 1L;
}
