package org.example.knowledgehub.ai.application.tutor;

import dev.langchain4j.community.store.memory.chat.redis.RedisChatMemoryStore;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.output.TokenUsage;
import org.example.knowledgehub.ai.harness.AiHarness;
import org.example.knowledgehub.ai.harness.adapter.langchain4j.LangChain4jExecutor;
import org.example.knowledgehub.ai.harness.adapter.langchain4j.RedisConversationMemory;
import org.example.knowledgehub.ai.harness.capability.rag.KnowledgeRetriever;
import org.example.knowledgehub.ai.harness.capability.rag.RagCapability;
import org.example.knowledgehub.ai.harness.capability.rag.RagSource;
import org.example.knowledgehub.ai.harness.context.AiContextManager;
import org.example.knowledgehub.service.ChatMessageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TutorAssistantTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private final ChatModel chat = mock(ChatModel.class);
    private final StreamingChatModel streaming = mock(StreamingChatModel.class);
    private final RedisChatMemoryStore redis = mock(RedisChatMemoryStore.class);
    private final ChatMessageService messages = mock(ChatMessageService.class);
    private final KnowledgeRetriever retriever = mock(KnowledgeRetriever.class);
    private final ConcurrentHashMap<Object, List<ChatMessage>> history = new ConcurrentHashMap<>();
    private final TutorAssistant tutor = tutorWithWindow(1_000_000);

    /** 装配：用进程内记忆模拟助教正在使用的 Redis 存储接口。 */
    @BeforeEach
    void setUp() {
        when(redis.getMessages(any())).thenAnswer(call -> history.getOrDefault(call.getArgument(0), List.of()));
        doAnswer(call -> {
            history.put(call.getArgument(0), List.copyOf(call.getArgument(1)));
            return null;
        }).when(redis).updateMessages(any(), any());
        when(messages.addChatMessage(anyLong(), anyLong(), anyString(), anyString(), nullable(String.class)))
                .thenReturn(true);
    }

    /** 验证：相同问题乱序完成时，每轮只保存自己召回的引用。 */
    @Test
    void keepsReferencesWithTheirRunWhenIdenticalQuestionsCompleteOutOfOrder() throws Exception {
        when(retriever.retrieve("同一个问题", 5, 0.65))
                .thenReturn(List.of(source("first")))
                .thenReturn(List.of(source("second")));
        var callbacks = new LinkedBlockingQueue<StreamingChatResponseHandler>();
        doAnswer(call -> {
            callbacks.add(call.getArgument(1));
            return null;
        }).when(streaming).chat(any(ChatRequest.class), any(StreamingChatResponseHandler.class));

        var first = tutor.answer("同一个问题", 11L, 1L).collectList().toFuture();
        var firstHandler = callbacks.poll(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        assertThat(firstHandler).isNotNull();
        var second = tutor.answer("同一个问题", 12L, 2L).collectList().toFuture();
        var secondHandler = callbacks.poll(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        assertThat(secondHandler).isNotNull();

        // 先完成第二轮，验证引用的归属不依赖模型完成顺序。
        answer(secondHandler, "第二个回答");
        answer(firstHandler, "第一个回答");
        assertThat(first.get(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)).containsExactly("第一个回答");
        assertThat(second.get(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)).containsExactly("第二个回答");
        verify(messages).addChatMessage(eq(11L), eq(1L), eq("第一个回答"), anyString(),
                argThat(json -> json.contains("\"embeddingId\":\"first\"") && !json.contains("second")));
        verify(messages).addChatMessage(eq(12L), eq(2L), eq("第二个回答"), anyString(),
                argThat(json -> json.contains("\"embeddingId\":\"second\"") && !json.contains("first")));
    }

    /** 验证：旧 Redis 记忆仍能用于续问，且空召回和检索故障遵循原有行为。 */
    @Test
    void continuesLegacyMemoryAndPreservesBothRetrievalFallbacks() {
        history.put(21L, List.of(UserMessage.from("旧问题"), AiMessage.from("旧回答")));
        when(retriever.retrieve("空召回", 5, 0.65)).thenReturn(List.of());
        when(retriever.retrieve("检索失败", 5, 0.65)).thenThrow(new IllegalStateException("Qdrant unavailable"));
        useStreamingAnswer();

        tutor.answer("空召回", 21L, 1L).collectList().block(TIMEOUT);
        tutor.answer("检索失败", 21L, 1L).collectList().block(TIMEOUT);

        // 校验请求和 Redis 状态，确保没有在迁移时丢失旧窗口或改变召回兜底。
        var requests = ArgumentCaptor.forClass(ChatRequest.class);
        verify(streaming, times(2)).chat(requests.capture(), any(StreamingChatResponseHandler.class));
        var first = requests.getAllValues().getFirst().messages();
        var second = requests.getValue().messages();
        assertThat(first).contains(UserMessage.from("旧问题"), AiMessage.from("旧回答"));
        assertThat(((UserMessage) first.getLast()).singleText()).contains("没有可用的补充信息");
        assertThat(second).contains(first.getLast());
        assertThat(second.getLast()).isEqualTo(UserMessage.from("检索失败"));
        assertThat(history.get(21L).getLast()).isEqualTo(AiMessage.from("回答"));
    }

    /** 验证：助教通过 Harness 按容量裁剪模型历史，保留旧 Redis 问答。 */
    @Test
    void trimsTheModelHistoryWithoutRemovingStoredLegacyTurns() {
        var older = UserMessage.from("旧问题".repeat(5_000));
        history.put(21L, List.of(older, AiMessage.from("旧回答"), UserMessage.from("近期问题"), AiMessage.from("近期回答")));
        when(retriever.retrieve("当前问题", 5, 0.65)).thenThrow(new IllegalStateException("Qdrant unavailable"));
        useStreamingAnswer();

        tutorWithWindow(30_000).answer("当前问题", 21L, 1L).collectList().block(TIMEOUT);

        var request = ArgumentCaptor.forClass(ChatRequest.class);
        verify(streaming).chat(request.capture(), any(StreamingChatResponseHandler.class));
        assertThat(request.getValue().messages()).hasSize(4)
                .contains(UserMessage.from("近期问题"), AiMessage.from("近期回答"), UserMessage.from("当前问题"));
        assertThat(history.get(21L)).contains(older, AiMessage.from("旧回答"));
    }

    /** 验证：标题使用本次响应的 Token 用量，并沿用原来的模型记忆。 */
    @Test
    void keepsTitleUsagePerCallAndUsesExistingMemory() {
        when(chat.chat(any(ChatRequest.class))).thenReturn(response("标题甲", new TokenUsage(8, 2)),
                response("标题乙", new TokenUsage(3, 4)));

        assertThat(tutor.title("甲问题").getTokenUsage()).isEqualTo(10L);
        var secondTitle = tutor.title("乙问题");
        assertThat(secondTitle.getTitle()).isEqualTo("标题乙");
        assertThat(secondTitle.getTokenUsage()).isEqualTo(7L);
        assertThat(history.get("default")).contains(UserMessage.from("甲问题"), AiMessage.from("标题乙"));
        verifyNoInteractions(retriever);
    }

    /** 验证：回答保存失败时，助教响应流不会正常完成。 */
    @Test
    void failsTheStreamWhenTheAnswerCannotBeSaved() {
        useStreamingAnswer();
        when(messages.addChatMessage(eq(11L), eq(1L), eq("回答"), anyString(), nullable(String.class)))
                .thenReturn(false);

        assertThatThrownBy(() -> tutor.answer("问题", 11L, 1L).collectList().block(TIMEOUT))
                .hasMessage("AI 回复保存失败");
    }

    /** 验证：模型故障仍会保存原有助教错误消息并终止流。 */
    @Test
    void recordsTheExistingErrorMessageWhenGenerationFails() {
        doAnswer(call -> {
            StreamingChatResponseHandler handler = call.getArgument(1);
            handler.onPartialResponse("未完成的回答");
            handler.onError(new IllegalStateException("模型失败"));
            return null;
        }).when(streaming).chat(any(ChatRequest.class), any(StreamingChatResponseHandler.class));

        assertThatThrownBy(() -> tutor.answer("问题", 11L, 1L).collectList().block(TIMEOUT)).hasMessage("模型失败");
        verify(messages).addChatMessage(eq(11L), eq(1L), eq("AI 回复失败: 模型失败"), anyString());
        // 生成前已保存增强后的问题，失败时不追加任何半截回答。
        var last = (UserMessage) history.get(11L).getLast();
        assertThat(last.singleText()).startsWith("问题").contains("没有可用的补充信息");
    }

    /** 装配：用指定上下文容量构造使用同一记忆适配器的助教。 */
    private TutorAssistant tutorWithWindow(int window) {
        var context = new AiContextManager(new RagCapability(), window, 8_192, 8_192);
        var harness = new AiHarness(new LangChain4jExecutor(() -> chat, () -> streaming), context);
        return new TutorAssistant(harness, new RedisConversationMemory(redis), messages, retriever);
    }

    /** 模拟：让流式模型返回固定回答及完成信号。 */
    private void useStreamingAnswer() {
        doAnswer(call -> {
            answer(call.getArgument(1), "回答");
            return null;
        }).when(streaming).chat(any(ChatRequest.class), any(StreamingChatResponseHandler.class));
    }

    /** 发送：在替身模型中按真实回调顺序发出文本和完成信号。 */
    private static void answer(StreamingChatResponseHandler handler, String text) {
        handler.onPartialResponse(text);
        handler.onCompleteResponse(response(text, new TokenUsage(1, 1)));
    }

    /** 构造：生成含测试文本和用量的 LangChain4j 响应。 */
    private static ChatResponse response(String text, TokenUsage tokens) {
        return ChatResponse.builder().aiMessage(AiMessage.from(text)).tokenUsage(tokens).build();
    }

    /** 构造：生成具有独立标识的知识候选。 */
    private static RagSource source(String id) {
        return new RagSource(id, 1, 42L, id + " document", id + " source text", 0.9);
    }
}
