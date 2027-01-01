package org.example.knowledgehub.ai.knowledge.ingestion.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 文档内容块（block）的内部模型。
 *
 * <p>将 DOCX 解析过程中的每一种元素抽象为一种 block 类型：
 * <ul>
 *   <li>{@code TYPE_PARAGRAPH} — 普通段落文本</li>
 *   <li>{@code TYPE_HEADING} — 标题（携带层级信息）</li>
 *   <li>{@code TYPE_TABLE} — 表格（Markdown 格式存储）</li>
 *   <li>{@code TYPE_LIST} — 列表（bullet 点连接的单字符串）</li>
 *   <li>{@code TYPE_IMAGE} — 图片（alt 文本）</li>
 * </ul>
 *
 * <p>所有类型均提供静态工厂方法构造实例。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContentBlock {

    public static final String TYPE_PARAGRAPH = "paragraph";
    public static final String TYPE_TABLE = "table";
    public static final String TYPE_LIST = "list";
    public static final String TYPE_IMAGE = "image";
    public static final String TYPE_HEADING = "heading";

    private String type;
    private String content;
    private int headingLevel;
    private List<String> listItems;
    private String rawText;

    public static ContentBlock paragraph(String text) {
        return ContentBlock.builder()
                .type(TYPE_PARAGRAPH)
                .content(text)
                .rawText(text)
                .build();
    }

    public static ContentBlock heading(int level, String text) {
        return ContentBlock.builder()
                .type(TYPE_HEADING)
                .headingLevel(level)
                .content(text)
                .rawText(text)
                .build();
    }

    public static ContentBlock table(String markdownTable) {
        return ContentBlock.builder()
                .type(TYPE_TABLE)
                .content(markdownTable)
                .rawText(markdownTable)
                .build();
    }

    public static ContentBlock list(List<String> items) {
        String content = String.join("\n", items.stream()
                .map(item -> "• " + item)
                .toList());
        return ContentBlock.builder()
                .type(TYPE_LIST)
                .content(content)
                .listItems(new ArrayList<>(items))
                .rawText(content)
                .build();
    }

    public static ContentBlock image(String altText) {
        return ContentBlock.builder()
                .type(TYPE_IMAGE)
                .content(altText)
                .rawText(altText)
                .build();
    }
}
