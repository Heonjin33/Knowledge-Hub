package org.example.knowledgehub.ai.harness;

import lombok.RequiredArgsConstructor;
import org.example.knowledgehub.ai.harness.adapter.langchain4j.LangChain4jExecutor;
import org.example.knowledgehub.ai.harness.api.AiMessage;
import org.example.knowledgehub.ai.harness.api.AiRequest;
import org.example.knowledgehub.ai.harness.api.AiResult;
import org.example.knowledgehub.ai.harness.api.AiStreamEvent;
import org.example.knowledgehub.ai.harness.capability.rag.RagCapability;
import org.example.knowledgehub.ai.harness.capability.rag.RagSource;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.List;

import static org.example.knowledgehub.ai.harness.api.AiMessage.Role.SYSTEM;
import static org.example.knowledgehub.ai.harness.api.AiMessage.Role.USER;

@Component
@RequiredArgsConstructor
public class AiHarness {

    private final LangChain4jExecutor executor;
    private final RagCapability rag;

    private record Prepared(List<AiMessage> messages, List<RagSource> sources) {}

    /** 生成：调用一次模型并返回完整回答和本轮元数据。 */
    public AiResult complete(AiRequest request) {
        Prepared prepared = prepare(request);
        return executor.complete(prepared.messages(), prepared.sources());
    }

    /** 推送：每次订阅独立准备模型输入并依次发出增量和完成事件。 */
    public Flux<AiStreamEvent> stream(AiRequest request) {
        Flux<AiStreamEvent> events = Flux.defer(() -> {
            Prepared prepared = prepare(request);
            return executor.stream(prepared.messages(), prepared.sources());
        });
        // 知识检索与既有 Redis 模型记忆使用阻塞客户端。
        return request.rag() != null || request.memory() != null
                ? events.subscribeOn(Schedulers.boundedElastic()) : events;
    }

    /** 装配：按调用方的明确选择加载知识和历史后构造本轮模型消息。 */
    private Prepared prepare(AiRequest request) {
        RagCapability.Augmentation augmentation = request.rag() == null
                ? new RagCapability.Augmentation(request.input(), List.of())
                : rag.augment(request.input(), request.rag());
        String input = augmentation.modelInput();

        // 兼容需要在开始生成前保存模型输入的助教记忆。
        List<AiMessage> messages = new ArrayList<>();
        if (request.memory() != null) {
            messages.addAll(request.memory().begin(request.systemPrompt(), input));
        } else {
            if (request.systemPrompt() != null) {
                messages.add(new AiMessage(SYSTEM, request.systemPrompt()));
            }
            messages.addAll(request.history());
        }
        messages.add(new AiMessage(USER, input));
        return new Prepared(messages, augmentation.sources());
    }
}
