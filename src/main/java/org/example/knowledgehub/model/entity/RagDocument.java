package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * RAG 知识文档实体。
 * <p>
 * 用于记录管理员上传到知识库的原始文档信息、入库状态以及切片/向量数量。
 */
@TableName(value = "rag_document")
@Data
public class RagDocument implements Serializable {

    /**
     * 知识文档主键。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 服务端保存的文件名，通常为 UUID 文件名，避免重名覆盖。
     */
    private String fileName;

    /**
     * 用户上传时的原始文件名，用于前端展示和写入向量元数据。
     */
    private String originalName;

    /**
     * 文档在后端本地磁盘中的保存路径。
     */
    private String filePath;

    /**
     * 文件类型，目前仅支持 docx。
     */
    private String fileType;

    /**
     * 文件大小，单位字节。
     */
    private Long fileSize;

    /**
     * 入库状态：0-已上传，1-已入库，2-入库失败，3-入库中。
     */
    private Integer status;

    /**
     * 文档解析切割后的文本片段数量。
     */
    private Integer segmentCount;

    /**
     * 成功写入向量数据库的向量数量。
     */
    private Integer vectorCount;

    /**
     * 入库失败时记录的错误信息，便于管理员排查。
     */
    private String errorMessage;

    /**
     * 上传该知识文档的管理员用户 ID。
     */
    private Long createdBy;

    /**
     * 记录创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 记录更新时间。
     */
    private LocalDateTime updateTime;

    /**
     * 逻辑删除字段：0-未删除，1-已删除。
     */
    @TableLogic
    private Integer isDelete;

    private static final long serialVersionUID = 1L;
}
