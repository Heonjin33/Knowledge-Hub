package org.example.knowledgehub.model.dto.classroom;

import lombok.Data;

import java.io.Serializable;

/**
 * 当前用户修改自己班级备注请求。
 */
@Data
public class MyClassRemarkRequest implements Serializable {

    /**
     * 班级 ID。
     */
    private Long classId;

    /**
     * 当前用户在该班级里的备注。
     */
    private String remark;

    private static final long serialVersionUID = 1L;
}
