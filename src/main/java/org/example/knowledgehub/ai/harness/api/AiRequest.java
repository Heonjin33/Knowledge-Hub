package org.example.knowledgehub.ai.harness.api;

import org.example.knowledgehub.ai.harness.capability.rag.RagOptions;

public record AiRequest(String systemPrompt, String input, RagOptions rag,
                        AiConversationMemory memory, Integer contextWindowTokens) {

    /** 构造：创建只包含本轮输入的单次模型请求。 */
    public AiRequest(String systemPrompt, String input) {
        this(systemPrompt, input, null, null, null);
    }
}
