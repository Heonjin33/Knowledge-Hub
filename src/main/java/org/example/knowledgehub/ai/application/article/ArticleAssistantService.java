package org.example.knowledgehub.ai.application.article;

import cn.hutool.json.JSONUtil;
import org.example.knowledgehub.ai.application.PromptResources;
import org.example.knowledgehub.ai.application.article.ArticleAssistantMemory.Session;
import org.example.knowledgehub.ai.application.article.ArticleAssistantMemory.Turn;
import org.example.knowledgehub.ai.harness.AiHarness;
import org.example.knowledgehub.ai.harness.api.AiMessage;
import org.example.knowledgehub.ai.harness.api.AiRequest;
import org.example.knowledgehub.ai.harness.api.AiStreamEvent;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.mapper.community.CommunityPostMapper;
import org.example.knowledgehub.model.entity.CommunityPost;
import org.example.knowledgehub.model.entity.CommunityPostFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class ArticleAssistantService {

    private static final Pattern EDGE_WHITESPACE = Pattern.compile("(?U)^[\\s\\uFEFF]+|[\\s\\uFEFF]+$");
    private static final int MESSAGE_OVERHEAD = 256;
    private static final String SYSTEM_PROMPT = PromptResources.read("prompt/article/system.txt");

    private final CommunityPostMapper posts;
    private final AiHarness harness;
    private final ArticleAssistantMemory memory;
    private final int contextWindowTokens;
    private final int maxOutputTokens;

    public record Reply(String conversationId, Flux<String> chunks) {}

    /** 配置：接入帖子、文章会话存储和共用的模型执行入口。 */
    public ArticleAssistantService(CommunityPostMapper posts, AiHarness harness,
                                   ArticleAssistantMemory memory,
                                   @Value("${community.article-assistant.context-window-tokens}") int contextWindowTokens,
                                   @Value("${langchain4j.open-ai.streaming-chat-model.max-tokens:8192}") int maxOutputTokens) {
        this.posts = posts;
        this.harness = harness;
        this.memory = memory;
        this.contextWindowTokens = contextWindowTokens;
        this.maxOutputTokens = maxOutputTokens;
    }

    /** 回答：在登录用户的文章会话内生成或回放本轮答案。 */
    public Reply answer(long userId, long postId, String conversationId, String turnId, String question, String selectedText) {
        // 在读取文章和记忆之前校验请求，限制用户文本及客户端会话标识的格式。
        question = trim(question);
        selectedText = trim(selectedText);
        ThrowUtils.throwIf(question.isEmpty() || question.codePointCount(0, question.length()) > 1_000,
                ErrorCode.PARAMS_ERROR, "问题须为 1 到 1000 个字符");
        ThrowUtils.throwIf(selectedText.codePointCount(0, selectedText.length()) > 2_000,
                ErrorCode.PARAMS_ERROR, "选中文字超过 2000 字，请缩小选区");

        String requestTurnId = turnId == null ? UUID.randomUUID().toString() : requestId(turnId, "turnId");
        // 首轮使用稳定的轮次 ID 建立会话，SSE 尚未收到会话 ID 时也能安全重试。
        String sessionId = conversationId == null ? requestTurnId : requestId(conversationId, "articleConversationId");
        Session session = loadSession(memory.key(userId, postId, sessionId), postId, conversationId == null);
        String userMessage = JSONUtil.createObj().set("question", question).set("selectedText", selectedText).toString();

        // 完成事件丢失后可以回放已保存的结果，重复请求不再次生成或追加记忆。
        for (Turn turn : session.snapshot().turns()) {
            if (turn.id().equals(requestTurnId)) {
                ThrowUtils.throwIf(!turn.userMessage().equals(userMessage), ErrorCode.PARAMS_ERROR, "重试时请保留原问题和选区");
                return new Reply(sessionId, Flux.just(turn.answer()));
            }
        }

        // 独立注入首轮文章快照，滑动窗口只保留问答文本。
        String modelMessage = JSONUtil.toJsonStr(Map.of(
                "article", Map.of("title", session.snapshot().title(), "content", session.snapshot().content()),
                "question", question,
                "selectedText", selectedText));
        // 按 UTF-8 字节保守估算输入，以完整正文和本轮输入为先，再给历史分配剩余额度。
        long remaining = (long) contextWindowTokens - maxOutputTokens - MESSAGE_OVERHEAD
                - inputSize(SYSTEM_PROMPT) - inputSize(modelMessage);
        ThrowUtils.throwIf(remaining < 0,
                ErrorCode.OPERATION_ERROR, "完整文章与问题超过模型的输入容量，暂时无法回答");
        List<Turn> history = recentHistory(session.snapshot().turns(), remaining);
        return new Reply(sessionId, generate(session, history, requestTurnId, userMessage, modelMessage));
    }

    /** 校验：读取本用户的文章会话，并在每轮检查帖子仍可阅读。 */
    private Session loadSession(String key, long postId, boolean firstTurn) {
        Session session = memory.find(key);
        if (session != null || !firstTurn) {
            // 续问只查询可见性和类型，使用已保存的文章版本，即使正文随后被编辑。
            requireArticle(posts.selectAssistantFormat(postId));
            ThrowUtils.throwIf(session == null, ErrorCode.CHAT_CONVERSATION_NOT_FOUND, "文章会话已过期，请重新提问");
            return session;
        }

        // 只有首次建立会话时才读取正文，快照数据全部来自帖子表。
        CommunityPost post = posts.selectAssistantSource(postId);
        requireArticle(post == null ? null : post.getContentFormat());
        return memory.create(key, post.getTitle(), post.getContent());
    }

    /** 筛选：按模型剩余容量从最新往前保留完整的问答对。 */
    private List<Turn> recentHistory(List<Turn> turns, long remaining) {
        int first = turns.size();
        // 从最新一轮开始扣减预算，超限时只移除更早的问答，不拆开问题和回答。
        while (first > 0) {
            Turn turn = turns.get(first - 1);
            remaining -= inputSize(turn.userMessage()) + inputSize(turn.answer()) + 32;
            if (remaining < 0) break;
            first--;
        }
        return turns.subList(first, turns.size());
    }

    /** 生成：使用已裁剪的文章历史流式回答，并在成功结束后提交整轮。 */
    private Flux<String> generate(Session session, List<Turn> history, String turnId,
                                  String userMessage, String modelMessage) {
        // 文章快照只加在本轮输入中，历史仍保留紧凑的问答对。
        List<AiMessage> messages = new ArrayList<>(history.size() * 2);
        for (Turn turn : history) {
            messages.add(new AiMessage(AiMessage.Role.USER, turn.userMessage()));
            messages.add(new AiMessage(AiMessage.Role.ASSISTANT, turn.answer()));
        }
        return harness.stream(new AiRequest(SYSTEM_PROMPT, messages, modelMessage))
                .concatMap(event -> switch (event) {
                    case AiStreamEvent.Delta delta -> Mono.just(delta.text());
                    case AiStreamEvent.Completed completed -> Mono.<String>fromRunnable(() -> {
                        // 只提交完整的非空回答，写入成功后才允许控制器发送 done。
                        String text = completed.result().text();
                        ThrowUtils.throwIf(text.isBlank(), ErrorCode.SYSTEM_ERROR, "文章助手没有生成回答，请重试");
                        memory.commit(session, new Turn(turnId, userMessage, text));
                    }).subscribeOn(Schedulers.boundedElastic());
                });
    }

    /** 校验：仅允许对仍可见的 Markdown 帖子使用文章助手。 */
    private void requireArticle(CommunityPostFormat format) {
        ThrowUtils.throwIf(format == null, ErrorCode.NOT_FOUND_ERROR, "帖子已删除或不存在");
        ThrowUtils.throwIf(format != CommunityPostFormat.MARKDOWN, ErrorCode.PARAMS_ERROR, "文章助手仅支持 Markdown 文章");
    }

    /** 规范：将客户端传入的轮次或会话 ID 转成统一格式的 UUID。 */
    private String requestId(String value, String field) {
        // 比较规范形式，拒绝 Java UUID 解析器能兼容的非完整写法。
        try {
            String canonical = UUID.fromString(value).toString();
            if (canonical.equalsIgnoreCase(value)) return canonical;
        } catch (IllegalArgumentException ignored) {
            // 统一将格式错误返回给客户端。
        }
        throw new BusinessException(ErrorCode.PARAMS_ERROR, field + " 必须是有效的 UUID");
    }

    /** 估算：以 UTF-8 字节数为模型文本预留保守输入额度。 */
    private int inputSize(String text) {
        return text.getBytes(StandardCharsets.UTF_8).length;
    }

    /** 清理：去掉用户输入首尾空白并将缺省选区归一为空字符串。 */
    private static String trim(String text) {
        return text == null ? "" : EDGE_WHITESPACE.matcher(text).replaceAll("");
    }
}
