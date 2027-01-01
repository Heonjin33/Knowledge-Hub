package org.example.knowledgehub.ai.harness.capability.rag;

import java.util.List;

@FunctionalInterface
public interface KnowledgeRetriever {

    /** 检索：按本次调用指定的数量和分数阈值查询参考片段。 */
    List<RagSource> retrieve(String query, int maxResults, double minScore);
}
