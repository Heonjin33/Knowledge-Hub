package org.example.knowledgehub.ai.harness;

import lombok.RequiredArgsConstructor;
import org.example.knowledgehub.ai.harness.adapter.langchain4j.LangChain4jExecutor;
import org.example.knowledgehub.ai.harness.api.AiRequest;
import org.example.knowledgehub.ai.harness.api.AiResult;
import org.example.knowledgehub.ai.harness.api.AiStreamEvent;
import org.example.knowledgehub.ai.harness.context.AiContextManager;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
@RequiredArgsConstructor
public class AiHarness {

    private final LangChain4jExecutor executor;
    private final AiContextManager context;

    /** 生成：调用一次模型并返回完整回答和本轮元数据。 */
    public AiResult complete(AiRequest request) {
        context.validateRequiredInput(request, false);
        var prepared = context.prepare(request, false);
        AiResult result = executor.complete(prepared.messages(), prepared.sources());
        // 完整回答返回应用前，先按场景存储策略完成本轮记忆写入。
        if (request.memory() != null) {
            request.memory().recordAnswer(result.text());
        }
        return result;
    }

    /** 推送：每次订阅独立准备模型输入并依次发出增量和完成事件。 */
    public Flux<AiStreamEvent> stream(AiRequest request) {
        // 必需内容超限在开始 SSE 前返回，由应用映射为对应业务错误。
        context.validateRequiredInput(request, true);
        Flux<AiStreamEvent> events = Flux.defer(() -> {
            var prepared = context.prepare(request, true);
            return executor.stream(prepared.messages(), prepared.sources());
        });
        // 知识检索和会话记忆使用阻塞客户端，完整回答写入后再转发完成事件。
        if (request.rag() != null || request.memory() != null) {
            events = events.subscribeOn(Schedulers.boundedElastic());
        }
        if (request.memory() != null) {
            events = events.concatMap(event -> {
                if (event instanceof AiStreamEvent.Completed completed) {
                    return Mono.fromRunnable(() -> request.memory().recordAnswer(completed.result().text()))
                            .subscribeOn(Schedulers.boundedElastic())
                            .thenReturn(event);
                }
                return Mono.just(event);
            });
        }
        return events;
    }
}
