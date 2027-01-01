package org.example.knowledgehub.ai.knowledge.ingestion.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 文档章节（section）的内部模型。
 *
 * <p>以标题为核心单元，聚合属于该章节的所有内容块。
 * level 表示标题层级（1=章、2=节、3=小节…），
 * startIndex 记录该章节在整篇文档所有 blocks 中的起始下标，
 * 用于追溯 chunk 在原始文档中的位置。
 *
 * @see ContentBlock
 * @see StructuredDocument
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentSection {

    private int level;
    private String heading;
    private List<ContentBlock> blocks;
    private int startIndex;

    public static DocumentSection of(int level, String heading) {
        return DocumentSection.builder()
                .level(level)
                .heading(heading)
                .blocks(new ArrayList<>())
                .build();
    }

    public void addBlock(ContentBlock block) {
        if (this.blocks == null) {
            this.blocks = new ArrayList<>();
        }
        this.blocks.add(block);
    }
}
