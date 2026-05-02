package org.example.knowledgehub.model.dto.classroom;

import lombok.Data;
import org.example.knowledgehub.common.PageRequest;

import java.io.Serializable;

/**
 * 班级成员分页查询请求。
 */
@Data
public class ClassMemberPageRequest extends PageRequest implements Serializable {

    /**
     * 成员昵称或账号关键字。当前预留字段，便于后续扩展搜索。
     */
    private String keyword;

    private static final long serialVersionUID = 1L;
}
