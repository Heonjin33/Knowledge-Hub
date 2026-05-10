package org.example.knowledgehub.ai.AiChatGenerator;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import reactor.core.publisher.Flux;

public interface AiChatGeneratorService {

    /**
     * 用户与 AI 交流
     * @param userMessage 用户提示词
     * @return 返回 AI 的回答
     */
    @SystemMessage(fromResource = "prompt/AI-chat-System-Prompt.txt")
    Flux<String> generateChatMessage(@UserMessage String userMessage, @MemoryId Long conversationId);

    /**
     * AI 总结会话标题
     * @param userMessage 用户初始提示词
     * @return 返回5-10个字的会话标题
     */
    @SystemMessage(fromResource = "prompt/AI-Conclusion.txt")
    String generateConversationTitle(@UserMessage String userMessage);
}
