package org.example.knowledgehub.ai.knowledge.ingestion.parser;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.xwpf.usermodel.*;
import org.example.knowledgehub.ai.knowledge.ingestion.model.ContentBlock;
import org.example.knowledgehub.ai.knowledge.ingestion.model.DocumentSection;
import org.example.knowledgehub.ai.knowledge.ingestion.model.MediaAsset;
import org.example.knowledgehub.ai.knowledge.ingestion.model.StructuredDocument;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 学术文档（DOCX）结构化解析器。
 *
 * <p>将 Word DOCX 文件解析为 {@link StructuredDocument} 内部模型，
 * 保留文档的标题层级（Heading）和内容块（ContentBlock）信息，
 * 为下游的语义分块提供结构化输入。
 *
 * <p>标题识别策略：
 * <ul>
 *   <li>优先使用 Word 原生样式名称（Heading1-6、Title 等）</li>
 *   <li>若样式缺失，则通过文本正则匹配中文序号（一、二、三…）
 *       或阿拉伯数字序号自动推断标题</li>
 * </ul>
 *
 * <p>内容块类型包括：段落、标题、表格（转为 Markdown）、列表。
 */
@Component
@Slf4j
public class AcademicDocumentParser {

    @Resource
    private MarkdownTableConverter tableConverter;

    /**
     * 从 InputStream 解析 DOCX，返回结构化文档。
     * 所有 IO 异常在内部处理，不会向外传播。
     */
    public StructuredDocument parseDocx(InputStream inputStream) {
        XWPFDocument document = null;
        try {
            document = new XWPFDocument(OPCPackage.open(inputStream));
            return buildStructuredDocument(document, null);
        } catch (Exception e) {
            log.error("Failed to parse DOCX from stream", e);
            throw new RuntimeException("Failed to parse DOCX from stream", e);
        } finally {
            closeQuietly(document);
        }
    }

    /**
     * 从文件路径解析 DOCX，返回结构化文档。
     *
     * @param filePath DOCX 文件系统路径
     */
    public StructuredDocument parseDocx(Path filePath) {
        XWPFDocument document = null;
        try {
            document = new XWPFDocument(OPCPackage.open(filePath.toFile()));
            return buildStructuredDocument(document, filePath.getFileName().toString());
        } catch (Exception e) {
            log.error("Failed to parse DOCX file: {}", filePath, e);
            throw new RuntimeException("Failed to parse DOCX file: " + filePath, e);
        } finally {
            closeQuietly(document);
        }
    }

    /**
     * 安全关闭 XWPFDocument，忽略所有异常，防止资源泄漏。
     */
    private void closeQuietly(XWPFDocument document) {
        if (document != null) {
            try {
                document.close();
            } catch (Exception e) {
                log.trace("Failed to close XWPFDocument", e);
            }
        }
    }

    /**
     * 遍历 DOCX 文档的每一个 BodyElement，
     * 根据元素类型（段落/表格）分配到对应内容块；
     * 遇到标题时结束当前 section 并开启新 section。
     */
    private StructuredDocument buildStructuredDocument(XWPFDocument document, String fileName) {
        List<DocumentSection> sections = new ArrayList<>();
        List<MediaAsset> mediaAssets = new ArrayList<>();
        String docTitle = "";
        List<ContentBlock> currentBlocks = new ArrayList<>();
        int currentLevel = 0;
        String currentHeading = "";
        int blockIndex = 0;

        for (IBodyElement element : document.getBodyElements()) {
            if (element instanceof XWPFParagraph paragraph) {
                String text = paragraph.getText();
                if (text == null || text.isBlank()) {
                    continue;
                }
                text = text.trim();

                if (docTitle.isEmpty() && !isHeading(paragraph)) {
                    docTitle = text;
                }

                if (isHeading(paragraph)) {
                    int level = getHeadingLevel(paragraph);
                    String headingText = extractHeadingText(paragraph);

                    if (!currentBlocks.isEmpty()) {
                        flushSection(sections, currentBlocks, currentLevel, currentHeading, blockIndex);
                        currentBlocks = new ArrayList<>();
                    }

                    if (level <= currentLevel) {
                        currentLevel = level;
                        currentHeading = headingText;
                    } else {
                        currentLevel = level;
                        currentHeading = headingText;
                    }
                    blockIndex = countTotalBlocks(sections);
                    currentBlocks.add(ContentBlock.heading(level, headingText));

                } else if (isListItem(paragraph)) {
                    List<String> listItems = extractListItems(paragraph);
                    if (!listItems.isEmpty()) {
                        currentBlocks.add(ContentBlock.list(listItems));
                    }
                } else {
                    currentBlocks.add(ContentBlock.paragraph(text));
                }

            } else if (element instanceof XWPFTable table) {
                String markdownTable = tableConverter.toMarkdown(table);
                if (!markdownTable.isBlank()) {
                    currentBlocks.add(ContentBlock.table(markdownTable));
                }
            }
        }

        if (!currentBlocks.isEmpty()) {
            flushSection(sections, currentBlocks, currentLevel, currentHeading, blockIndex);
        }

        if (sections.isEmpty()) {
            sections.add(DocumentSection.builder()
                    .level(0).heading("").blocks(new ArrayList<>()).startIndex(0).build());
        }

        return StructuredDocument.builder()
                .title(docTitle)
                .originalFileName(fileName)
                .sections(sections)
                .mediaAssets(mediaAssets)
                .build();
    }

    /**
     * 将累积的 blocks 封装为一个 DocumentSection 并加入列表。
     * 用于在标题切换时提交当前 section。
     */
    private void flushSection(List<DocumentSection> sections, List<ContentBlock> blocks,
                              int level, String heading, int startIndex) {
        sections.add(DocumentSection.builder()
                .level(level)
                .heading(heading)
                .blocks(new ArrayList<>(blocks))
                .startIndex(startIndex)
                .build());
    }

    private int countTotalBlocks(List<DocumentSection> sections) {
        return sections.stream().mapToInt(s -> s.getBlocks() != null ? s.getBlocks().size() : 0).sum();
    }

    /**
     * 判断段落是否为标题。
     * 先检查 Word 原生样式（Heading、Title、H1-6），
     * 若无样式则通过正则匹配中文/阿拉伯序号模式。
     */
    private boolean isHeading(XWPFParagraph paragraph) {
        if (paragraph.getStyle() == null) {
            String text = paragraph.getText();
            if (text == null || text.isBlank()) return false;
            text = text.trim();
            return text.length() <= 100 && (
                    text.matches("^[一二三四五六七八九十百\\d].*") ||
                    text.matches("^[第][一二三四五六七八九十百\\d]+[章节].*") ||
                    text.matches("^\\d+[\\.、：:].*") ||
                    text.matches("^(Chapter|Section|Part|第|章|节).*")
            );
        }
        String styleName = paragraph.getStyle();
        if (styleName == null) return false;
        return styleName.contains("Heading") || styleName.contains("Title") ||
               styleName.matches(".*H[1-6].*");
    }

    /**
     * 从段落中提取标题层级。
     * 样式名含 HeadingN/HN 时直接解析；否则按序号模式推断。
     * 章节级（一、二、三…）返回 1，二级序号（1. 2.）返回 2，默认 3。
     */
    private int getHeadingLevel(XWPFParagraph paragraph) {
        String styleName = paragraph.getStyle();
        if (styleName != null) {
            Matcher m = Pattern.compile("Heading(\\d+)").matcher(styleName);
            if (m.find()) return Integer.parseInt(m.group(1));
            Matcher m2 = Pattern.compile("H([1-6])").matcher(styleName);
            if (m2.find()) return Integer.parseInt(m2.group(1));
        }
        String text = paragraph.getText();
        if (text == null) return 3;
        text = text.trim();
        if (text.matches("^[第][一二三四五六七八九十百\\d]+[章节].*")) return 1;
        if (text.matches("^[一二三四五六七八九十百\\d]+[\\.、：:].*")) return 2;
        if (text.matches("^\\d+\\..*")) return 2;
        return 3;
    }

    /**
     * 提取段落标题文本并去除序号前缀（中文序号或阿拉伯序号）。
     * 保留纯标题内容供后续使用。
     */
    private String extractHeadingText(XWPFParagraph paragraph) {
        String text = paragraph.getText();
        if (text == null) return "";
        text = text.trim();
        text = text.replaceFirst("^[第][一二三四五六七八九十百\\d]+[章节节]*\\s*", "");
        text = text.replaceFirst("^[一二三四五六七八九十百\\d]+[\\.、：:)]\\s*", "");
        text = text.replaceFirst("^\\d+[\\.、：:)]\\s*", "");
        return text;
    }

    /**
     * 判断段落是否为列表项。
     * 匹配常见列表前缀：短横/星号/圆点、数字序号、特殊符号。
     */
    private boolean isListItem(XWPFParagraph paragraph) {
        String text = paragraph.getText();
        if (text == null || text.isBlank()) return false;
        text = text.trim();
        return text.matches("^[\\-\\*\\•\\◦\\▪][\\s].*") ||
               text.matches("^\\d+[\\.、\\)][\\s].*") ||
               text.matches("^[\\u25E6\\u25AA\\u25CF][\\s].*");
    }

    private List<String> extractListItems(XWPFParagraph paragraph) {
        List<String> items = new ArrayList<>();
        String text = paragraph.getText();
        if (text == null || text.isBlank()) return items;
        text = text.trim();
        text = text.replaceFirst("^[\\-\\*\\•\\◦\\▪]\\s*", "");
        text = text.replaceFirst("^\\d+[\\.、\\)]\\s*", "");
        text = text.replaceFirst("^[\\u25E6\\u25AA\\u25CF]\\s*", "");
        if (!text.isBlank()) items.add(text);
        return items;
    }
}
