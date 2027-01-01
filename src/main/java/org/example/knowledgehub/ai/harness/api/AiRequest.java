package org.example.knowledgehub.ai.harness.api;

import org.example.knowledgehub.ai.harness.capability.rag.RagOptions;

import java.util.List;

public record AiRequest(String systemPrompt, List<AiMessage> history, String input,
                        RagOptions rag, AiConversationMemory memory) {

    /** 复制：固定本轮普通历史的内容，避免订阅期间受调用方修改。 */
    public AiRequest {
        history = List.copyOf(history);
        // 模型记忆和显式历史各自代表完整的历史来源。
        if (memory != null && !history.isEmpty()) {
            throw new IllegalArgumentException("AI 请求只能选择一种会话历史来源");
        }
    }

    /** 构造：创建使用显式历史且无需检索的请求。 */
    public AiRequest(String systemPrompt, List<AiMessage> history, String input) {
        this(systemPrompt, history, input, null, null);
    }
}
