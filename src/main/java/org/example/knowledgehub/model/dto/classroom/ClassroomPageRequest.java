package org.example.knowledgehub.model.dto.classroom;

import lombok.Data;
import org.example.knowledgehub.common.PageRequest;

import java.io.Serializable;

/**
 * 班级分页查询请求。
 */
@Data
public class ClassroomPageRequest extends PageRequest implements Serializable {

    /**
     * 班级名称关键字。
     */
    private String keyword;

    /**
     * 班级状态筛选：0-停用，1-正常。
     */
    private Integer status;

    private static final long serialVersionUID = 1L;
}
