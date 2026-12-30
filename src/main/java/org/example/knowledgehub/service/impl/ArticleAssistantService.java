package org.example.knowledgehub.service.impl;

import cn.hutool.json.JSONUtil;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import org.example.knowledgehub.ai.article.ArticleAssistantGenerator;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.mapper.community.CommunityPostMapper;
import org.example.knowledgehub.model.entity.CommunityPost;
import org.example.knowledgehub.model.entity.CommunityPostFormat;
import org.springframework.beans.factory.ObjectFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class ArticleAssistantService {

    private static final Pattern EDGE_WHITESPACE = Pattern.compile("(?U)^[\\s\\uFEFF]+|[\\s\\uFEFF]+$");
    private static final int MESSAGE_OVERHEAD = 256;

    private final CommunityPostMapper posts;
    private final ObjectFactory<StreamingChatModel> streamingModels;
    private final int contextWindowTokens;
    private final int maxOutputTokens;

    public ArticleAssistantService(CommunityPostMapper posts, ObjectFactory<StreamingChatModel> streamingModels,
                                   @Value("${community.article-assistant.context-window-tokens}") int contextWindowTokens,
                                   @Value("${langchain4j.open-ai.streaming-chat-model.max-tokens:8192}") int maxOutputTokens) {
        this.posts = posts;
        this.streamingModels = streamingModels;
        this.contextWindowTokens = contextWindowTokens;
        this.maxOutputTokens = maxOutputTokens;
    }

    /** The controller checks the reader's Session. All active community posts are readable by signed-in users. */
    public Flux<String> answer(long postId, String question, String selectedText) {
        question = trim(question);
        selectedText = trim(selectedText);
        ThrowUtils.throwIf(question.isEmpty() || question.codePointCount(0, question.length()) > 1_000,
                ErrorCode.PARAMS_ERROR, "问题须为 1 到 1000 个字符");
        ThrowUtils.throwIf(selectedText.codePointCount(0, selectedText.length()) > 2_000,
                ErrorCode.PARAMS_ERROR, "选中文字超过 2000 字，请缩小选区");

        CommunityPost post = posts.selectAssistantSource(postId);
        ThrowUtils.throwIf(post == null, ErrorCode.NOT_FOUND_ERROR, "帖子已删除或不存在");
        ThrowUtils.throwIf(post.getContentFormat() != CommunityPostFormat.MARKDOWN,
                ErrorCode.PARAMS_ERROR, "文章助手仅支持 Markdown 文章");

        String turn = JSONUtil.toJsonStr(Map.of(
                "article", Map.of("title", post.getTitle(), "content", post.getContent()),
                "question", question,
                "selectedText", selectedText));
        // UTF-8 bytes give a conservative input estimate for the configured byte-level model.
        long inputEstimate = turn.getBytes(StandardCharsets.UTF_8).length
                + ArticleAssistantGenerator.SYSTEM_PROMPT.getBytes(StandardCharsets.UTF_8).length
                + MESSAGE_OVERHEAD;
        ThrowUtils.throwIf(inputEstimate + maxOutputTokens > contextWindowTokens,
                ErrorCode.OPERATION_ERROR, "完整文章与问题超过模型的输入容量，暂时无法回答");

        return Flux.defer(() -> AiServices.builder(ArticleAssistantGenerator.class)
                .streamingChatModel(streamingModels.getObject())
                .build()
                .answer(turn));
    }

    private static String trim(String text) {
        return text == null ? "" : EDGE_WHITESPACE.matcher(text).replaceAll("");
    }
}
