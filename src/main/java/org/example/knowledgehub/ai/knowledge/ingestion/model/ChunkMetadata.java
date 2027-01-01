package org.example.knowledgehub.ai.knowledge.ingestion.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 语义 chunk 的元数据标签。
 *
 * <p>由 LLM 自动生成，包含五个维度：
 * <ul>
 *   <li>{@code summary} — 片段核心内容的简短摘要（≤100字）</li>
 *   <li>{@code keywords} — 3-5 个核心关键词</li>
 *   <li>{@code topic} — 所属学科主题（如：词汇、写作、阅读）</li>
 *   <li>{@code intent} — 语义意图类型（definition、example、explanation 等）</li>
 *   <li>{@code difficulty} — 内容难度级别（basic、intermediate、advanced）</li>
 * </ul>
 *
 * <p>元数据在入库时随 chunk 正文一起存入 Qdrant payload，
 * 支持按 topic/intent 做过滤检索。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChunkMetadata {

    private String summary;
    private String keywords;
    private String topic;
    private String intent;
    private String difficulty;

    public Map<String, String> toMap() {
        return Map.of(
                "summary", summary != null ? summary : "",
                "keywords", keywords != null ? keywords : "",
                "topic", topic != null ? topic : "general",
                "intent", intent != null ? intent : "explanation",
                "difficulty", difficulty != null ? difficulty : "basic"
        );
    }
}
