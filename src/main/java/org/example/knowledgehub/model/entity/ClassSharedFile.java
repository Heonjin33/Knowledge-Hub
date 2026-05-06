package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级共享文件实体，对应 class_shared_file 表。
 * 记录教师上传到班级空间的文件元数据、磁盘保存位置和上传人信息。
 */
@TableName(value = "class_shared_file")
@Data
public class ClassSharedFile implements Serializable {

    /**
     * 共享文件主键，使用 MyBatis-Plus 雪花算法生成。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 文件所属班级 ID。
     */
    private Long classId;

    /**
     * 上传教师的用户 ID。
     */
    private Long uploaderId;

    /**
     * 服务端保存的文件名，通常为 UUID 文件名。
     */
    private String fileName;

    /**
     * 用户上传时的原始文件名，用于前端展示和下载文件名。
     */
    private String originalName;

    /**
     * 文件在服务端本地磁盘中的保存路径。
     */
    private String filePath;

    /**
     * 文件 MIME 类型。
     */
    private String contentType;

    /**
     * 文件大小，单位字节。
     */
    private Long fileSize;

    /**
     * 文件备注说明。
     */
    private String description;

    /**
     * 逻辑删除字段：0-未删除，1-已删除。
     */
    @TableLogic
    private Integer isDelete;

    /**
     * 记录创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 记录更新时间。
     */
    private LocalDateTime updateTime;

    private static final long serialVersionUID = 1L;
}
