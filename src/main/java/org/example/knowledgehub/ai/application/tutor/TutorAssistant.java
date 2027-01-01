package org.example.knowledgehub.ai.application.tutor;

import cn.hutool.json.JSONUtil;
import org.example.knowledgehub.ai.application.PromptResources;
import org.example.knowledgehub.ai.harness.AiHarness;
import org.example.knowledgehub.ai.harness.adapter.langchain4j.RedisConversationMemory;
import org.example.knowledgehub.ai.harness.api.AiRequest;
import org.example.knowledgehub.ai.harness.api.AiResult;
import org.example.knowledgehub.ai.harness.api.AiStreamEvent;
import org.example.knowledgehub.ai.harness.capability.rag.KnowledgeRetriever;
import org.example.knowledgehub.ai.harness.capability.rag.RagOptions;
import org.example.knowledgehub.ai.harness.capability.rag.RagSource;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.entity.TitleResult;
import org.example.knowledgehub.model.enums.ChatMessageTypeEnum;
import org.example.knowledgehub.service.ChatMessageService;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class TutorAssistant {

    private static final String CHAT_PROMPT = PromptResources.read("prompt/tutor/system.txt");
    private static final String TITLE_PROMPT = PromptResources.read("prompt/tutor/title.txt");
    private static final String RAG_PROMPT = PromptResources.read("prompt/tutor/rag-context.txt");
    private static final String NO_RESULTS = PromptResources.read("prompt/tutor/rag-no-results.txt");
    private static final String LEGACY_TITLE_MEMORY_ID = "default";
    private static final int MEMORY_MESSAGES = 20;

    private final AiHarness harness;
    private final RedisConversationMemory memory;
    private final ChatMessageService messages;
    private final RagOptions chatRag;

    /** 配置：为助教答疑接入现有知识库并沿用召回阈值和提示词。 */
    public TutorAssistant(AiHarness harness, RedisConversationMemory memory, ChatMessageService messages,
                          KnowledgeRetriever retriever) {
        this.harness = harness;
        this.memory = memory;
        this.messages = messages;
        this.chatRag = new RagOptions(retriever, 5, 0.65, (question, context) -> RAG_PROMPT.formatted(question, context),
                NO_RESULTS);
    }

    /** 回答：为已通过权限校验的会话流式答疑并保存本轮回答与引用。 */
    public Flux<String> answer(String question, Long conversationId, Long userId) {
        return Flux.defer(() -> {
            // 由 Harness 准备上下文、管理模型记忆，并把本轮引用交还给业务存储。
            var turn = memory.open(conversationId, MEMORY_MESSAGES);
            var request = new AiRequest(CHAT_PROMPT, question, chatRag, turn, null);
            return Flux.defer(() -> harness.stream(request))
                    .onErrorResume(error -> saveError(conversationId, userId, error))
                    .concatMap(event -> switch (event) {
                        case AiStreamEvent.Delta delta -> Mono.just(delta.text());
                        case AiStreamEvent.Completed completed -> Mono.<String>fromRunnable(
                                () -> saveAnswer(conversationId, userId, completed.result()))
                                .subscribeOn(Schedulers.boundedElastic());
                    });
        });
    }

    /** 命名：使用既有的标题提示和记忆生成标题，并记录本次调用用量。 */
    public TitleResult title(String question) {
        // 保留原 AI Services 在没有显式记忆 ID 时选用的旧 Redis 键。
        var turn = memory.open(LEGACY_TITLE_MEMORY_ID, MEMORY_MESSAGES);
        AiResult result = harness.complete(new AiRequest(TITLE_PROMPT, question, null, turn, null));
        return new TitleResult(result.text(), result.totalTokens() == null ? 0L : result.totalTokens());
    }

    /** 保存：在报告流完成之前写入回答和现有格式的引用 JSON。 */
    private void saveAnswer(Long conversationId, Long userId, AiResult result) {
        String references = result.sources().isEmpty() ? null
                : JSONUtil.toJsonStr(result.sources().stream().map(TutorAssistant::referenceDoc).toList());
        boolean saved = messages.addChatMessage(conversationId, userId, result.text(), ChatMessageTypeEnum.AI.getValue(), references);
        ThrowUtils.throwIf(!saved, ErrorCode.OPERATION_ERROR, "AI 回复保存失败");
    }

    /** 记录：沿用助教聊天历史中的生成失败提示并继续传递原错误。 */
    private Mono<AiStreamEvent> saveError(Long conversationId, Long userId, Throwable error) {
        // 生成失败也要写入原有的 AI 错误消息，且不发送成功结束事件。
        return Mono.fromRunnable(() -> messages.addChatMessage(conversationId, userId,
                        "AI 回复失败: " + error.getMessage(), ChatMessageTypeEnum.AI.getValue()))
                .subscribeOn(Schedulers.boundedElastic()).then(Mono.error(error));
    }

    /** 映射：将本轮引用转换为历史消息已经使用的数据库字段。 */
    private static Map<String, Object> referenceDoc(RagSource source) {
        Map<String, Object> reference = new LinkedHashMap<>();
        reference.put("embeddingId", source.embeddingId());
        reference.put("chunkId", source.chunkIndex());
        reference.put("documentId", source.documentId());
        reference.put("documentTitle", source.documentTitle());
        reference.put("content", source.content());
        reference.put("score", source.score());
        return reference;
    }
}
