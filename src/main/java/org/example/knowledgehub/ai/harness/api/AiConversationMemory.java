package org.example.knowledgehub.ai.harness.api;

import java.util.List;

@FunctionalInterface
public interface AiConversationMemory {

    /** 准备：读取既有消息并记录本轮发给模型的用户消息。 */
    List<AiMessage> begin(String systemPrompt, String modelInput);
}
