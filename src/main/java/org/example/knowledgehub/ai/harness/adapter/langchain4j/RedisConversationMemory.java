package org.example.knowledgehub.ai.harness.adapter.langchain4j;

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
public class RedisConversationMemory {

    private final RedisChatMemoryStore store;

    /** 打开：按既有 Redis 编码和调用方的存储窗口打开会话记忆。 */
    public AiConversationMemory open(Object memoryId, int maxMessages) {
        return new Turn(MessageWindowChatMemory.builder().id(memoryId).maxMessages(maxMessages).chatMemoryStore(store).build());
    }

    private record Turn(ChatMemory memory) implements AiConversationMemory {

        /** 读取：使用旧 Redis 消息格式获取当前问题之前的模型记忆。 */
        @Override
        public List<AiMessage> history() {
            return memory.messages().stream().map(Turn::toAiMessage).toList();
        }

        /** 记录：沿用助教先保存发给模型的问题再开始生成的行为。 */
        @Override
        public void recordInput(String systemPrompt, String modelInput) {
            if (systemPrompt != null) {
                memory.add(SystemMessage.from(systemPrompt));
            }
            memory.add(UserMessage.from(modelInput));
        }

        /** 提交：将成功生成的回答追加至现有 Redis 记忆。 */
        @Override
        public void recordAnswer(String answer) {
            memory.add(dev.langchain4j.data.message.AiMessage.from(answer));
        }

        /** 转换：将已有 Redis 文本消息还原为 Harness 的角色消息。 */
        private static AiMessage toAiMessage(ChatMessage message) {
            return switch (message) {
                case SystemMessage system -> new AiMessage(AiMessage.Role.SYSTEM, system.text());
                case UserMessage user -> new AiMessage(AiMessage.Role.USER, user.singleText());
                case dev.langchain4j.data.message.AiMessage ai -> new AiMessage(AiMessage.Role.ASSISTANT, ai.text());
                default -> throw new IllegalStateException("Redis 会话记忆包含不支持的消息类型 " + message.type());
            };
        }
    }
}
