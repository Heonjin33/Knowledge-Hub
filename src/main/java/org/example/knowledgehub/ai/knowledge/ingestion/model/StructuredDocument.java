package org.example.knowledgehub.ai.knowledge.ingestion.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 解析后的完整文档内部模型。
 *
 * <p>包含文档标题、原始文件名、章节列表和媒体资源列表。
 * allBlocks() 方法将所有章节的内容块平铺为一个列表，
 * 方便后续遍历处理。
 *
 * @see DocumentSection
 * @see ContentBlock
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StructuredDocument {

    private String title;
    private String originalFileName;
    @Builder.Default
    private List<DocumentSection> sections = new ArrayList<>();
    @Builder.Default
    private List<MediaAsset> mediaAssets = new ArrayList<>();
    private Map<String, Object> docMetadata;

    public List<ContentBlock> allBlocks() {
        List<ContentBlock> all = new ArrayList<>();
        for (DocumentSection section : sections) {
            if (section.getBlocks() != null) {
                all.addAll(section.getBlocks());
            }
        }
        return all;
    }
}
