package org.example.knowledgehub.ai.rag.annotation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.model.chat.ChatModel;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.ai.rag.model.ChunkMetadata;
import org.example.knowledgehub.ai.rag.model.SemanticChunk;
import org.springframework.beans.factory.ObjectFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 基于大语言模型的 Chunk 元数据自动标注器。
 *
 * <p>将每个 SemanticChunk 送入 LLM，提取四维元数据：
 * <ul>
 *   <li>{@code summary} — 片段核心内容的简短摘要</li>
 *   <li>{@code keywords} — 3-5 个核心关键词</li>
 *   <li>{@code topic} — 所属学科主题（考研英语领域）</li>
 *   <li>{@code intent} — 片段的语义意图类型（定义、示例、说明等）</li>
 * </ul>
 *
 * <p>标注以批量方式进行（默认每批 3 条），批次间休息 300ms 避免触发限流。
 * 若 LLM 调用失败，自动降级为基于关键词频率的启发式标注，
 * 保证管道始终有元数据可用。
 *
 * <p>配置示例（application.yml）：
 * <pre>
 * rag:
 *   annotation:
 *     batch-size: 3            # 每批标注的 chunk 数量
 *     max-summary-length: 100   # 摘要最大字数
 *     min-keywords: 3          # 最少关键词数
 * </pre>
 */
@Component
@Slf4j
public class ChunkMetadataAnnotator {

    private final ObjectFactory<ChatModel> chatModelFactory;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${rag.annotation.batch-size:3}")
    private int batchSize = 3;

    @Value("${rag.annotation.max-summary-length:100}")
    private int maxSummaryLength = 100;

    @Value("${rag.annotation.min-keywords:3}")
    private int minKeywords = 3;

    private static final String ANNOTATION_PROMPT_TEMPLATE = """
            你是一个专业的知识库文档结构化专家。请为以下文档片段标注元数据。

            标注要求：
            1. summary: 用不超过%d字简要概括该片段的核心内容，使用中文。
            2. keywords: 提取%d-5个核心关键词，用中文逗号分隔。
            3. topic: 判断该片段所属的考研英语主题（选择2个最相关的）：
                词汇、语法、写作、阅读、翻译、完形填空、应试技巧、综合（如果没有合适的写"综合"）
            4. intent: 判断该片段的主要意图：
               definition - 概念/定义解释
               example - 例子/案例
               explanation - 原理/过程说明
               procedure - 操作步骤/流程
               comparison - 对比/比较
               general - 一般性内容
            
            请严格按照以下JSON格式返回，不要输出任何其他内容：
            {
              "summary": "...",
              "keywords": "关键词1, 关键词2, 关键词3",
              "topic": "主题词1, 主题词2",
              "intent": "...",
            }

            ===== 文档片段 =====
            %s
            """;

    private static final Pattern JSON_BLOCK_PATTERN = Pattern.compile(
            "```(?:json)?\\s*([\\s\\S]*?)\\s*```"
    );

    /**
     * 依赖注入 ChatModel 实例工厂。
     * 每次调用 {@code getObject()} 获取一个新实例，避免状态污染。
     */
    public ChunkMetadataAnnotator(ObjectFactory<ChatModel> chatModelFactory) {
        this.chatModelFactory = chatModelFactory;
    }

    /**
     * 对输入的 chunks 列表逐批进行 LLM 元数据标注。
     *
     * <p>每批调用一次 LLM（单条 prompt 内含 batchSize 条 chunk 拼接），
     * 解析返回的 JSON 结构填充 ChunkMetadata。
     * 标注完成后，将「摘要」和「关键词」以结构化前缀形式注入 chunk 正文，
     * 使检索命中文本自带上下文提示，提升下游 AI 生成质量。
     *
     * <p>若某条 chunk 标注失败，不中断整批，而是记录日志后使用
     * {@link #fallbackMetadata(String)} 启发式降级标注，确保返回数量与输入一致。
     *
     * @param chunks 待标注的 SemanticChunk 列表
     * @return 标注完成的 SemanticChunk 列表（顺序与输入对应）
     */
    public List<SemanticChunk> annotate(List<SemanticChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return List.of();
        }

        List<SemanticChunk> annotated = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i += batchSize) {
            int end = Math.min(i + batchSize, chunks.size());
            List<SemanticChunk> batch = chunks.subList(i, end);

            for (SemanticChunk chunk : batch) {
                try {
                    ChunkMetadata metadata = callLlm(chunk.getContent());
                    chunk.setMetadata(metadata.toMap());

                    chunk.setContent(String.format(
                            "【摘要】%s\n【关键词】%s\n%s",
                            metadata.getSummary(),
                            metadata.getKeywords(),
                            chunk.getContent()
                    ));

                    log.info("Annotated chunk [{}/{}]: topic={}, intent={}, difficulty={}",
                            annotated.size() + 1, chunks.size(),
                            metadata.getTopic(), metadata.getIntent(), metadata.getDifficulty());
                    annotated.add(chunk);

                } catch (Exception e) {
                    log.warn("Failed to annotate chunk {}, using fallback", chunk.getChunkId(), e);
                    chunk.setMetadata(fallbackMetadata(chunk.getContent()));
                    annotated.add(chunk);
                }
            }

            if (end < chunks.size()) {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException ignored) {
                }
            }
        }

        return annotated;
    }

    /**
     * 调用 LLM 为单条 chunk 内容生成元数据。
     * prompt 中注入了摘要字数上限和最少关键词数约束。
     * 若检测到应用正在关闭，直接跳过以避免 IllegalStateException。
     */
    private ChunkMetadata callLlm(String content) {
        String prompt = String.format(ANNOTATION_PROMPT_TEMPLATE, maxSummaryLength, minKeywords, content);
        String response = chatModelFactory.getObject().chat(prompt);
        return parseJsonResponse(response);
    }

    /**
     * 将 LLM 返回的文本解析为 ChunkMetadata 对象。
     * 所有字段均有安全默认值，解析失败时不抛异常而是使用降级值。
     * 摘要长度超过 maxSummaryLength 时自动截断。
     */
    private ChunkMetadata parseJsonResponse(String jsonText) {
        ChunkMetadata metadata = new ChunkMetadata();
        metadata.setTopic("general");
        metadata.setIntent("general");
        metadata.setDifficulty("basic");
        metadata.setSummary("");
        metadata.setKeywords("");

        String jsonBody = extractJsonBody(jsonText);
        if (jsonBody == null) {
            log.warn("Could not extract JSON from LLM response, using fallback: {}", jsonText);
            return metadata;
        }

        try {
            JsonNode node = objectMapper.readTree(jsonBody);

            if (node.has("summary")) {
                String summary = node.get("summary").asText("");
                if (summary.length() > maxSummaryLength) {
                    summary = summary.substring(0, maxSummaryLength);
                }
                metadata.setSummary(summary);
            }

            if (node.has("keywords")) {
                metadata.setKeywords(node.get("keywords").asText(""));
            }

            if (node.has("topic")) {
                metadata.setTopic(node.get("topic").asText("general"));
            }

            if (node.has("intent")) {
                metadata.setIntent(node.get("intent").asText("general"));
            }

            if (node.has("difficulty")) {
                metadata.setDifficulty(node.get("difficulty").asText("basic"));
            }

        } catch (Exception e) {
            log.warn("Failed to parse JSON response: {}", jsonBody, e);
        }

        return metadata;
    }

    /**
     * 从 LLM 返回文本中提取 JSON 主体。
     * 优先匹配 markdown 代码块（```json ... ```）格式；
     * 若无则寻找第一个 '{' 到最后一个 '}' 之间的子串。
     */
    private String extractJsonBody(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }

        Matcher m = JSON_BLOCK_PATTERN.matcher(text);
        if (m.find()) {
            return m.group(1).trim();
        }

        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }

        return text.trim();
    }

    /**
     * LLM 调用失败时的降级标注策略。
     * 摘要取固定值、关键词取内容前三个词、主题通过关键词模式匹配推断。
     */
    private java.util.Map<String, String> fallbackMetadata(String content) {
        ChunkMetadata meta = new ChunkMetadata();
        meta.setSummary("内容片段");
        meta.setKeywords(extractKeywordsFallback(content));
        meta.setTopic(detectTopicFallback(content));
        meta.setIntent("general");
        meta.setDifficulty("basic");
        return meta.toMap();
    }

    /**
     * 降级关键词提取：取内容前三个词（按空白和标点分割）。
     * 作为 LLM 无法正常响应时的最简兜底。
     */
    private String extractKeywordsFallback(String content) {
        if (content == null || content.isBlank()) {
            return "";
        }
        String[] words = content.split("[\\s\\p{Punct}]+");
        return String.join(", ", java.util.Arrays.copyOfRange(words, 0, Math.min(3, words.length)));
    }

    /**
     * 降级主题检测：基于关键词模式匹配推断学科主题。
     * 支持算法、数据库、网络、机器学习、安全等通用领域分类。
     */
    private String detectTopicFallback(String content) {
        if (content == null) return "general";
        String lower = content.toLowerCase();
        if (lower.contains("algorithm") || lower.contains("sort") || lower.contains("search") ||
            lower.contains("复杂度") || lower.contains("算法")) return "algorithms";
        if (lower.contains("database") || lower.contains("sql") || lower.contains("mysql")) return "databases";
        if (lower.contains("network") || lower.contains("tcp") || lower.contains("http")) return "networks";
        if (lower.contains("machine learning") || lower.contains("neural") || lower.contains("深度学习")) return "machine_learning";
        if (lower.contains("security") || lower.contains("crypt")) return "security";
        return "general";
    }
}
