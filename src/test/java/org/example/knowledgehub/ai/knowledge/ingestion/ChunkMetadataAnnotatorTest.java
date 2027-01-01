package org.example.knowledgehub.ai.knowledge.ingestion;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.example.knowledgehub.ai.harness.AiHarness;
import org.example.knowledgehub.ai.harness.adapter.langchain4j.LangChain4jExecutor;
import org.example.knowledgehub.ai.harness.capability.rag.RagCapability;
import org.example.knowledgehub.ai.harness.context.AiContextManager;
import org.example.knowledgehub.ai.knowledge.ingestion.annotation.ChunkMetadataAnnotator;
import org.example.knowledgehub.ai.knowledge.ingestion.model.SemanticChunk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChunkMetadataAnnotatorTest {

    private final ChatModel model = mock(ChatModel.class);
    private final AiHarness harness = new AiHarness(new LangChain4jExecutor(() -> model, () -> null),
            new AiContextManager(new RagCapability(), 1_000_000, 8_192, 8_192));
    private final ChunkMetadataAnnotator annotator = new ChunkMetadataAnnotator(harness);

    /** 设置：在不启动 Spring 容器时使用现有标注默认值。 */
    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(annotator, "batchSize", 3);
        ReflectionTestUtils.setField(annotator, "maxSummaryLength", 100);
        ReflectionTestUtils.setField(annotator, "minKeywords", 3);
    }

    /** 验证：迁到 Harness 后，标注仍向模型传入原内容并写入原有元数据。 */
    @Test
    void annotatesThroughHarnessWithTheExistingPromptAndFormat() {
        when(model.chat(any(ChatRequest.class))).thenReturn(ChatResponse.builder().aiMessage(AiMessage.from("""
                {"summary":"语法概述","keywords":"语法，从句，句式","topic":"语法","intent":"definition"}
                """)).build());
        var chunk = SemanticChunk.builder().content("语法片段原文").build();

        assertThat(annotator.annotate(List.of(chunk))).containsExactly(chunk);
        assertThat(chunk.getContent()).isEqualTo("【摘要】语法概述\n【关键词】语法，从句，句式\n语法片段原文");
        assertThat(chunk.getMetadata()).containsEntry("topic", "语法").containsEntry("intent", "definition");
        var request = ArgumentCaptor.forClass(ChatRequest.class);
        verify(model).chat(request.capture());
        assertThat(request.getValue().messages()).hasSize(1);
        assertThat(((UserMessage) request.getValue().messages().getFirst()).singleText()).contains("语法片段原文");
    }

    /** 验证：模型故障时入库标注仍能返回原片段和降级元数据。 */
    @Test
    void stillFallsBackWhenTheModelFails() {
        when(model.chat(any(ChatRequest.class))).thenThrow(new IllegalStateException("model unavailable"));
        var chunk = SemanticChunk.builder().content("语法片段原文").build();

        assertThat(annotator.annotate(List.of(chunk))).containsExactly(chunk);
        assertThat(chunk.getContent()).isEqualTo("语法片段原文");
        assertThat(chunk.getMetadata()).containsEntry("summary", "内容片段");
    }
}
