package org.example.knowledgehub.ai.harness.api;

import org.example.knowledgehub.ai.harness.capability.rag.RagSource;

import java.util.List;

public record AiResult(String text, Long totalTokens, List<RagSource> sources) {

    /** 复制：固定本轮放入模型输入的引用来源。 */
    public AiResult {
        sources = List.copyOf(sources);
    }
}
