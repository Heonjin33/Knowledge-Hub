package org.example.knowledgehub.ai.knowledge.ingestion.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 语义分块后的最小检索单元。
 *
 * <p>包含分块 ID、原始正文、所属标题路径（"父标题 > 子标题"）、
 * 章节层级、父标题名称，以及由 LLM 生成的元数据。
 *
 * <p>content 在 LLM 标注后会追加「【摘要】…【关键词】…」前缀，
 * 使检索命中文本自带上下文，提升下游 AI 生成的准确性。
 *
 * @see ChunkMetadata
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SemanticChunk {

    private String chunkId;
    private String content;
    private String headingPath;
    private int sectionLevel;
    private String parentTitle;
    private Map<String, String> metadata;
}
