package org.example.knowledgehub.ai.utils;

import dev.langchain4j.model.chat.listener.ChatModelErrorContext;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.chat.listener.ChatModelRequestContext;
import dev.langchain4j.model.chat.listener.ChatModelResponseContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Component
@Slf4j
public class TokenCounterListener implements ChatModelListener {

    private static final String REQ_START_TIME_KEY = "req_start_time";

    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong totalInputTokens = new AtomicLong(0);
    private final AtomicLong totalOutputTokens = new AtomicLong(0);

    @Override
    public void onRequest(ChatModelRequestContext requestContext) {
        totalRequests.incrementAndGet();
        requestContext.attributes().put(REQ_START_TIME_KEY, System.currentTimeMillis());
    }

    @Override
    public void onResponse(ChatModelResponseContext responseContext) {
        var metadata = responseContext.chatResponse().metadata();
        if (metadata != null && metadata.tokenUsage() != null) {
            var usage = metadata.tokenUsage();
            long inputTokens = usage.inputTokenCount();
            long outputTokens = usage.outputTokenCount();
            long totalTokens = usage.totalTokenCount();

            totalInputTokens.addAndGet(inputTokens);
            totalOutputTokens.addAndGet(outputTokens);

            Long startTime = (Long) responseContext.attributes().get(REQ_START_TIME_KEY);
            long duration = startTime != null ? System.currentTimeMillis() - startTime : -1;

            log.info("[Token统计] 单次 | InputTokens={}, OutputTokens={}, TotalTokens={}, 耗时={}ms",
                    inputTokens, outputTokens, totalTokens, duration);
            log.info("[Token统计] 全局累计 | 请求次数={}, InputTokens={}, OutputTokens={}, TotalTokens={}",
                    totalRequests.get(), totalInputTokens.get(), totalOutputTokens.get(),
                    totalInputTokens.get() + totalOutputTokens.get());
        } else {
            log.warn("[Token统计] 未能获取TokenUsage，可能模型不支持或未返回");
        }
    }

    @Override
    public void onError(ChatModelErrorContext errorContext) {
        Long startTime = (Long) errorContext.attributes().get(REQ_START_TIME_KEY);
        long duration = startTime != null ? System.currentTimeMillis() - startTime : -1;
        log.error("[Token统计] 请求失败 | 耗时={}ms | 错误: {}", duration, errorContext.error().getMessage());
    }

    public long getTotalRequests() {
        return totalRequests.get();
    }

    public long getTotalInputTokens() {
        return totalInputTokens.get();
    }

    public long getTotalOutputTokens() {
        return totalOutputTokens.get();
    }
}
