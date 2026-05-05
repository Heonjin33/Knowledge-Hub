package org.example.knowledgehub.model.dto.rag;

import lombok.Data;

import java.io.Serializable;

/**
 * RAG 召回测试请求。
 * <p>
 * 管理员可通过该请求验证某个用户问题能从向量库召回哪些知识片段。
 */
@Data
public class RagSearchTestRequest implements Serializable {

    /**
     * 测试问题，会被转换为向量后到 Qdrant 中检索。
     */
    private String query;

    /**
     * 最多召回的知识片段数量，不传时使用默认值。
     */
    private Integer maxResults;

    /**
     * 最低相似度分数，不传时使用默认值。
     */
    private Double minScore;

    private static final long serialVersionUID = 1L;
}
