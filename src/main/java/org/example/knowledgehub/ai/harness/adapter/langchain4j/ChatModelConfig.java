package org.example.knowledgehub.ai.harness.adapter.langchain4j;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

/**
 * ChatModel 多实例配置。
 *
 * <p>将 {@link ChatModel} 和 {@link StreamingChatModel} 从单例 Bean 改造为 prototype 作用域，
 * 配合 {@link org.springframework.beans.factory.ObjectFactory} 延迟获取，
 * 使每次请求都能拿到独立的模型实例。
 *
 * <p>使用 {@code @Value} 直接注入配置值，避免与 LangChain4j
 * 自动配置的 {@code @ConfigurationProperties} 发生绑定冲突。
 */
@Configuration
@Slf4j
public class ChatModelConfig {

    @Value("${langchain4j.open-ai.chat-model.base-url}")
    private String chatModelBaseUrl;

    @Value("${langchain4j.open-ai.chat-model.api-key}")
    private String chatModelApiKey;

    @Value("${langchain4j.open-ai.chat-model.model-name}")
    private String chatModelName;

    @Value("${langchain4j.open-ai.chat-model.log-requests:false}")
    private Boolean chatModelLogRequests;

    @Value("${langchain4j.open-ai.chat-model.log-responses:false}")
    private Boolean chatModelLogResponses;

    @Value("${langchain4j.open-ai.chat-model.max-tokens:8192}")
    private Integer chatModelMaxTokens;

    @Value("${langchain4j.open-ai.streaming-chat-model.base-url}")
    private String streamingModelBaseUrl;

    @Value("${langchain4j.open-ai.streaming-chat-model.api-key}")
    private String streamingModelApiKey;

    @Value("${langchain4j.open-ai.streaming-chat-model.model-name}")
    private String streamingModelName;

    @Value("${langchain4j.open-ai.streaming-chat-model.log-requests:false}")
    private Boolean streamingModelLogRequests;

    @Value("${langchain4j.open-ai.streaming-chat-model.log-responses:false}")
    private Boolean streamingModelLogResponses;

    @Value("${langchain4j.open-ai.streaming-chat-model.max-tokens:8192}")
    private Integer streamingModelMaxTokens;

    /**
     * 非流式 ChatModel prototype Bean。
     * 每次通过 {@link org.springframework.beans.factory.ObjectFactory#getObject()} 获取时都会创建新的实例。
     */
    @Bean
    @Scope("prototype")
    public ChatModel chatModel() {
        log.info("[ChatModelConfig] 创建新的 ChatModel prototype 实例 | model={}", chatModelName);
        return OpenAiChatModel.builder()
                .baseUrl(chatModelBaseUrl)
                .apiKey(chatModelApiKey)
                .modelName(chatModelName)
                .logRequests(chatModelLogRequests)
                .logResponses(chatModelLogResponses)
                .maxTokens(chatModelMaxTokens)
                .build();
    }

    /**
     * 流式 StreamingChatModel prototype Bean。
     * 每次通过 {@link org.springframework.beans.factory.ObjectFactory#getObject()} 获取时都会创建新的实例。
     */
    @Bean
    @Scope("prototype")
    public StreamingChatModel streamingChatModel() {
        log.info("[ChatModelConfig] 创建新的 StreamingChatModel prototype 实例 | model={}", streamingModelName);
        return OpenAiStreamingChatModel.builder()
                .baseUrl(streamingModelBaseUrl)
                .apiKey(streamingModelApiKey)
                .modelName(streamingModelName)
                .logRequests(streamingModelLogRequests)
                .logResponses(streamingModelLogResponses)
                .maxTokens(streamingModelMaxTokens)
                .build();
    }
}
