package org.example.knowledgehub.ai.application.article;

import cn.hutool.json.JSONUtil;
import org.example.knowledgehub.ai.application.PromptResources;
import org.example.knowledgehub.ai.application.article.ArticleAssistantMemory.Session;
import org.example.knowledgehub.ai.application.article.ArticleAssistantMemory.Turn;
import org.example.knowledgehub.ai.harness.AiHarness;
import org.example.knowledgehub.ai.harness.api.AiContextOverflowException;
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

import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class ArticleAssistantService {

    private static final Pattern EDGE_WHITESPACE = Pattern.compile("(?U)^[\\s\\uFEFF]+|[\\s\\uFEFF]+$");
    private static final String SYSTEM_PROMPT = PromptResources.read("prompt/article/system.txt");

    private final CommunityPostMapper posts;
    private final AiHarness harness;
    private final ArticleAssistantMemory memory;
    private final int contextWindowTokens;

    public record Reply(String conversationId, Flux<String> chunks) {}

    /** 配置：接入帖子、文章会话存储和共用的模型执行入口。 */
    public ArticleAssistantService(CommunityPostMapper posts, AiHarness harness,
                                   ArticleAssistantMemory memory,
                                   @Value("${community.article-assistant.context-window-tokens}") int contextWindowTokens) {
        this.posts = posts;
        this.harness = harness;
        this.memory = memory;
        this.contextWindowTokens = contextWindowTokens;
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
        var request = new AiRequest(SYSTEM_PROMPT, modelMessage, null,
                memory.conversation(session, requestTurnId, userMessage), contextWindowTokens);
        try {
            // Harness 负责预算分配和完整记忆提交，Controller 继续负责 SSE 结束事件。
            return new Reply(sessionId, harness.stream(request)
                    .ofType(AiStreamEvent.Delta.class).map(AiStreamEvent.Delta::text));
        } catch (AiContextOverflowException error) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "完整文章与问题超过模型的输入容量，暂时无法回答");
        }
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

    /** 清理：去掉用户输入首尾空白并将缺省选区归一为空字符串。 */
    private static String trim(String text) {
        return text == null ? "" : EDGE_WHITESPACE.matcher(text).replaceAll("");
    }
}
