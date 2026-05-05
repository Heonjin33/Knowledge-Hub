package org.example.knowledgehub.model.vo.rag;

import lombok.Data;

import java.io.Serializable;

/**
 * RAG 召回测试结果。
 * <p>
 * 每条记录表示向量库召回的一个知识片段及其相似度分数。
 */
@Data
public class RagSearchMatchVO implements Serializable {

    /**
     * 向量数据库中的 point ID。
     */
    private String embeddingId;

    /**
     * 相似度分数，越接近 1 代表越相关。
     */
    private Double score;

    /**
     * 召回的知识片段文本。
     */
    private String text;

    /**
     * 片段所属知识文档 ID。
     */
    private Long documentId;

    /**
     * 片段所属知识文档名称。
     */
    private String fileName;

    /**
     * 片段在文档切片结果中的序号。
     */
    private Integer chunkIndex;

    private static final long serialVersionUID = 1L;
}
