package org.example.knowledgehub.ai.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

/**
 * ChatModel 多实例配置。
 * <p>
 * 将 {@link ChatModel} 和 {@link StreamingChatModel} 从单例 Bean 改造为 prototype 作用域，
 * 配合 {@link ObjectFactory} 延迟获取，使每次请求都能拿到独立的模型实例，消除并发阻塞瓶颈。
 * <p>
 * 配置来源为 application.yml 中的 {@code langchain4j.open-ai.chat-model} 和
 * {@code langchain4j.open-ai.streaming-chat-model} 节点。
 */
@Configuration
@ConfigurationProperties(prefix = "langchain4j.open-ai")
@Data
@Slf4j
public class ChatModelConfig {

    private ChatModelProperties chatModel = new ChatModelProperties();
    private StreamingChatModelProperties streamingChatModel = new StreamingChatModelProperties();

    @Data
    public static class ChatModelProperties {
        private String baseUrl;
        private String apiKey;
        private String modelName;
        private Boolean logRequests = false;
        private Boolean logResponses = false;
        private Integer maxTokens;
    }

    @Data
    public static class StreamingChatModelProperties {
        private String baseUrl;
        private String apiKey;
        private String modelName;
        private Boolean logRequests = false;
        private Boolean logResponses = false;
        private Integer maxTokens;
    }

    /**
     * 非流式 ChatModel prototype Bean。
     * 每次通过 {@link ObjectFactory#getObject()} 获取时都会创建新的实例。
     */
    @Bean
    @Scope("prototype")
    public ChatModel chatModel() {
        log.info("[ChatModelConfig] 创建新的 ChatModel prototype 实例 | model={}", chatModel.getModelName());
        return OpenAiChatModel.builder()
                .baseUrl(chatModel.getBaseUrl())
                .apiKey(chatModel.getApiKey())
                .modelName(chatModel.getModelName())
                .logRequests(chatModel.getLogRequests())
                .logResponses(chatModel.getLogResponses())
                .maxTokens(chatModel.getMaxTokens())
                .build();
    }

    /**
     * 流式 StreamingChatModel prototype Bean。
     * 每次通过 {@link ObjectFactory#getObject()} 获取时都会创建新的实例。
     */
    @Bean
    @Scope("prototype")
    public StreamingChatModel streamingChatModel() {
        log.info("[ChatModelConfig] 创建新的 StreamingChatModel prototype 实例 | model={}", streamingChatModel.getModelName());
        return OpenAiStreamingChatModel.builder()
                .baseUrl(streamingChatModel.getBaseUrl())
                .apiKey(streamingChatModel.getApiKey())
                .modelName(streamingChatModel.getModelName())
                .logRequests(streamingChatModel.getLogRequests())
                .logResponses(streamingChatModel.getLogResponses())
                .maxTokens(streamingChatModel.getMaxTokens())
                .build();
    }
}
