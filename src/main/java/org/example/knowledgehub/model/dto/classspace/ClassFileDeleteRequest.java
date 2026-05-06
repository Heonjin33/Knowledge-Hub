package org.example.knowledgehub.model.dto.classspace;

import lombok.Data;

import java.io.Serializable;

/**
 * 删除班级共享文件请求。
 * 只有教师可以根据共享文件 ID 删除班级空间文件。
 */
@Data
public class ClassFileDeleteRequest implements Serializable {

    /**
     * 共享文件 ID。
     */
    private Long fileId;

    private static final long serialVersionUID = 1L;
}
