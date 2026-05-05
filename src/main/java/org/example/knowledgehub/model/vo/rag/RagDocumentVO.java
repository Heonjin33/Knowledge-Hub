package org.example.knowledgehub.model.vo.rag;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * RAG 知识文档展示对象。
 * <p>
 * 返回给管理员前端，用于展示文档状态、切片数量和入库结果。
 */
@Data
public class RagDocumentVO implements Serializable {

    /**
     * 知识文档 ID。
     */
    private Long id;

    /**
     * 服务端保存文件名。
     */
    private String fileName;

    /**
     * 上传时的原始文件名。
     */
    private String originalName;

    /**
     * 文件类型。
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
     * 文档切片数量。
     */
    private Integer segmentCount;

    /**
     * 写入向量数量。
     */
    private Integer vectorCount;

    /**
     * 失败信息。
     */
    private String errorMessage;

    /**
     * 上传管理员 ID。
     */
    private Long createdBy;

    /**
     * 创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    private LocalDateTime updateTime;

    private static final long serialVersionUID = 1L;
}
