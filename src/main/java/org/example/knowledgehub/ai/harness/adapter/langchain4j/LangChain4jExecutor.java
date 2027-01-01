package org.example.knowledgehub.ai.harness.adapter.langchain4j;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.PartialResponse;
import dev.langchain4j.model.chat.response.PartialResponseContext;
import dev.langchain4j.model.chat.response.PartialThinking;
import dev.langchain4j.model.chat.response.PartialThinkingContext;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.chat.response.StreamingHandle;
import lombok.RequiredArgsConstructor;
import org.example.knowledgehub.ai.harness.api.AiMessage;
import org.example.knowledgehub.ai.harness.api.AiResult;
import org.example.knowledgehub.ai.harness.api.AiStreamEvent;
import org.example.knowledgehub.ai.harness.capability.rag.RagSource;
import org.springframework.beans.factory.ObjectFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Component
@RequiredArgsConstructor
public class LangChain4jExecutor {

    private final ObjectFactory<ChatModel> models;
    private final ObjectFactory<StreamingChatModel> streamingModels;

    /** 生成：使用独立的同步模型实例获取文本和本次调用用量。 */
    public AiResult complete(List<AiMessage> messages, List<RagSource> sources) {
        ChatResponse response = models.getObject().chat(toRequest(messages));
        return new AiResult(response.aiMessage().text(), totalTokens(response), sources);
    }

    /** 转接：将流式模型的文本、完成和失败回调转成同一条响应流。 */
    public Flux<AiStreamEvent> stream(List<AiMessage> messages, List<RagSource> sources) {
        return Flux.create(sink -> {
            // 先注册取消回调，保证首个模型回调到达前取消也能向上游传播。
            var handler = new StreamResponse(sink, sources);
            sink.onCancel(handler::cancelUpstream);
            if (!sink.isCancelled()) {
                streamingModels.getObject().chat(toRequest(messages), handler);
            }
        });
    }

    /** 转换：在适配器内将通用角色消息映射为 LangChain4j 模型输入。 */
    private ChatRequest toRequest(List<AiMessage> messages) {
        return ChatRequest.builder().messages(messages.stream().<ChatMessage>map(message -> switch (message.role()) {
            case SYSTEM -> SystemMessage.from(message.text());
            case USER -> UserMessage.from(message.text());
            case ASSISTANT -> dev.langchain4j.data.message.AiMessage.from(message.text());
        }).toList()).build();
    }

    /** 读取：从当前响应取得用量，保留供应商未返回用量的状态。 */
    private static Long totalTokens(ChatResponse response) {
        var usage = response.tokenUsage();
        if (usage == null || usage.totalTokenCount() == null) {
            return null;
        }
        return usage.totalTokenCount().longValue();
    }

    @RequiredArgsConstructor
    private static class StreamResponse implements StreamingChatResponseHandler {

        private final FluxSink<AiStreamEvent> sink;
        private final List<RagSource> sources;
        private final StringBuilder answer = new StringBuilder();
        private final AtomicReference<StreamingHandle> handle = new AtomicReference<>();
        private final AtomicBoolean terminated = new AtomicBoolean();
        private final AtomicBoolean upstreamCancelled = new AtomicBoolean();

        /** 追加：在模型生成期间转发并累积可见文本。 */
        @Override
        public void onPartialResponse(String text) {
            // 取消或结束之后到达的回调不能继续输出内容。
            if (!sink.isCancelled() && !terminated.get()) {
                answer.append(text);
                sink.next(new AiStreamEvent.Delta(text));
            }
        }

        /** 追加：从可见文本的回调上下文取得取消句柄并转发文本。 */
        @Override
        public void onPartialResponse(PartialResponse response, PartialResponseContext context) {
            rememberHandle(context.streamingHandle());
            onPartialResponse(response.text());
        }

        /** 记录：在推理阶段取得上游取消句柄。 */
        @Override
        public void onPartialThinking(PartialThinking thinking, PartialThinkingContext context) {
            rememberHandle(context.streamingHandle());
        }

        /** 完成：在最后一段文本之后发出一次完整结果。 */
        @Override
        public void onCompleteResponse(ChatResponse response) {
            // 业务层只在收到这条事件后提交完整问答。
            if (!sink.isCancelled() && terminated.compareAndSet(false, true)) {
                sink.next(new AiStreamEvent.Completed(new AiResult(answer.toString(), totalTokens(response), sources)));
                sink.complete();
            }
        }

        /** 失败：结束流并将底层异常交给调用方处理。 */
        @Override
        public void onError(Throwable error) {
            if (!sink.isCancelled() && terminated.compareAndSet(false, true)) {
                sink.error(error);
            }
        }

        /** 记录：保存供应商提供的句柄并处理先到达的取消请求。 */
        private void rememberHandle(StreamingHandle streamingHandle) {
            handle.compareAndSet(null, streamingHandle);
            if (sink.isCancelled()) {
                cancelUpstream();
            }
        }

        /** 取消：供应商提供句柄后最多取消上游流一次。 */
        private void cancelUpstream() {
            StreamingHandle streamingHandle = handle.get();
            if (streamingHandle != null && upstreamCancelled.compareAndSet(false, true)) {
                streamingHandle.cancel();
            }
        }
    }
}
