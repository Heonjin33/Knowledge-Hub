package org.example.knowledgehub.ai.harness.capability.rag;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
public class RagCapability {

    public record Augmentation(String modelInput, List<RagSource> sources) {}

    /** 增强：为本轮输入注入可用片段，并返回同一轮的结构化来源。 */
    public Augmentation augment(String input, RagOptions options) {
        List<RagSource> sources;
        try {
            // 只保留真正送入模型的片段，使引用与输入一致。
            sources = options.retriever().retrieve(input, options.maxResults(), options.minScore()).stream()
                    .filter(source -> source.content() != null && !source.content().isBlank())
                    .toList();
        } catch (RuntimeException error) {
            // 召回故障沿用原问题继续生成，区别于成功检索但未命中的情况。
            log.warn("知识检索失败，本轮将跳过知识增强 | type={}", error.getClass().getSimpleName());
            return new Augmentation(input, List.of());
        }
        String context = sources.isEmpty() ? options.noResultsContext() : sources.stream()
                .map(RagSource::content)
                .collect(Collectors.joining("\n\n"));
        return new Augmentation(context.isBlank() ? input : options.renderInput().apply(input, context), sources);
    }
}
