package org.example.knowledgehub.ai.application.tutor;

import dev.langchain4j.community.store.memory.chat.redis.RedisChatMemoryStore;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import lombok.RequiredArgsConstructor;
import org.example.knowledgehub.ai.harness.api.AiConversationMemory;
import org.example.knowledgehub.ai.harness.api.AiMessage;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
class TutorChatMemory {

    private final RedisChatMemoryStore store;

    /** 打开：按现有 Redis 键和二十条消息窗口打开助教记忆。 */
    Turn open(Object memoryId) {
        return new Turn(MessageWindowChatMemory.builder().id(memoryId).maxMessages(20).chatMemoryStore(store).build());
    }

    record Turn(ChatMemory memory) implements AiConversationMemory {

        /** 准备：沿用原有 SDK 的读写顺序读取历史并记录送入模型的问题。 */
        @Override
        public List<AiMessage> begin(String systemPrompt, String modelInput) {
            // 旧会话保存增强后的问题，读取历史后再追加本轮消息以沿用窗口行为。
            memory.add(SystemMessage.from(systemPrompt));
            List<AiMessage> history = memory.messages().stream().map(Turn::toAiMessage).toList();
            memory.add(UserMessage.from(modelInput));
            return history;
        }

        /** 记录：将成功生成的助教回答追加至现有 Redis 记忆。 */
        void appendAnswer(String answer) {
            memory.add(dev.langchain4j.data.message.AiMessage.from(answer));
        }

        /** 转换：将已有 Redis 文本消息还原为 Harness 的角色消息。 */
        private static AiMessage toAiMessage(ChatMessage message) {
            return switch (message) {
                case SystemMessage system -> new AiMessage(AiMessage.Role.SYSTEM, system.text());
                case UserMessage user -> new AiMessage(AiMessage.Role.USER, user.singleText());
                case dev.langchain4j.data.message.AiMessage ai -> new AiMessage(AiMessage.Role.ASSISTANT, ai.text());
                default -> throw new IllegalStateException("助教记忆包含不支持的消息类型 " + message.type());
            };
        }
    }
}
