package org.example.knowledgehub.ai.knowledge.ingestion.chunking;

import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.ai.knowledge.ingestion.model.ContentBlock;
import org.example.knowledgehub.ai.knowledge.ingestion.model.DocumentSection;
import org.example.knowledgehub.ai.knowledge.ingestion.model.SemanticChunk;
import org.example.knowledgehub.ai.knowledge.ingestion.model.StructuredDocument;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 基于语义边界的文档分块器。
 *
 * <p>分块策略以「标题段落」为语义边界：检测到标题时结束当前 chunk 并开启新块，
 * 确保每个 chunk 的主题独立性。块大小通过三个阈值控制——
 * {@code minChunkSize} 避免过短碎片，{@code targetChunkSize} 为推荐大小，
 * {@code maxChunkSize} 为硬上限。存在子标题时允许额外 {@code subheadingBonus} 空间，
 * 以容纳标题下方紧跟的完整内容组。
 *
 * <p>当段落累积超过 {@code targetChunkSize} 时，按「最后一个可断句的位置」切割，
 * 优先保留句子完整性；超长段落（> maxChunkSize）则退化为按句子拼接。
 *
 * <p>配置示例（application.yml）：
 * <pre>
 * rag:
 *   chunker:
 *     min-size: 100      # chunk 最少字符数
 *     target-size: 800   # 建议大小（触发切割）
 *     max-size: 1500     # 硬上限
 *     subheading-bonus: 200  # 含子标题时的额外配额
 * </pre>
 */
@Component
@Slf4j
public class SemanticChunker {

    /**
     * chunk 最少字符数。长度低于此值的 chunk 直接丢弃，
     * 避免过短碎片污染向量库检索质量。
     */
    @Value("${rag.chunker.min-size:100}")
    private int minChunkSize = 100;

    /**
     * 建议 chunk 字符数。当累积内容达到此值时开始考虑切割，
     * 切割点选在最后一个完整句子之后。
     */
    @Value("${rag.chunker.target-size:800}")
    private int targetChunkSize = 800;

    /**
     * chunk 硬上限字符数。任何情况下单个 chunk 不会超过此值
     *（含子标题时加 subheadingBonus）。
     */
    @Value("${rag.chunker.max-size:1500}")
    private int maxChunkSize = 1500;

    /**
     * 含子标题时允许超出 maxChunkSize 的额外字符配额。
     * 子标题通常伴随紧密相关的正文，将其拆分会导致语义割裂。
     */
    @Value("${rag.chunker.subheading-bonus:200}")
    private int subheadingBonus = 200;

    /**
     * 识别中文句子结束符：。！？以及全角分号。
     * 用于在中文文档中寻找自然的断句边界。
     */
    private static final Pattern CHINESE_SENTENCE_END = Pattern.compile(
            "[。！？；.!?;]"
    );
    /**
     * 识别英文句子结束符：. ! ?。
     * 在含英文的段落中配合 CHINESE_SENTENCE_END 共同使用。
     */
    private static final Pattern ENGLISH_SENTENCE_END = Pattern.compile(
            "[.!?]"
    );

    /**
     * 将结构化文档切分为语义 chunks。
     *
     * <p>遍历文档层级（sections -> blocks），以标题为语义分割点：
     * 遇到 {@code TYPE_HEADING} 时，若当前累积内容已达到最小长度则提交一个 chunk；
     * 随后以此标题开启新的累积区。段落和列表直接追加到当前累积区。
     * 当累积长度超过 targetChunkSize 时，按最后一个完整句子边界切割。
     * 超出 maxChunkSize 的超长段落退化为按句子拼接。
     *
     * @param document 已按文档结构解析的 StructuredDocument
     * @return 按语义边界切分后的 SemanticChunk 列表
     */
    public List<SemanticChunk> chunk(StructuredDocument document) {
        List<SemanticChunk> chunks = new ArrayList<>();
        StringBuilder currentChunk = new StringBuilder();
        List<String> currentHeadingPath = new ArrayList<>();
        int currentSectionLevel = 0;
        String currentParentTitle = "";
        boolean hasSubheading = false;

        for (DocumentSection section : document.getSections()) {
            String sectionHeading = section.getHeading() != null ? section.getHeading() : "";

            if (!sectionHeading.isBlank()) {
                currentHeadingPath.add(sectionHeading);
                currentSectionLevel = section.getLevel();
                currentParentTitle = sectionHeading;
            }

            for (ContentBlock block : section.getBlocks()) {
                if (block.getContent() == null || block.getContent().isBlank()) {
                    continue;
                }

                String text = block.getContent().trim();

                if (block.getType().equals(ContentBlock.TYPE_HEADING)) {
                    if (!currentChunk.isEmpty() && currentChunk.length() >= minChunkSize) {
                        chunks.add(buildChunk(currentChunk.toString(), new ArrayList<>(currentHeadingPath),
                                currentSectionLevel, currentParentTitle, hasSubheading));
                        currentChunk = new StringBuilder();
                        hasSubheading = false;
                    }
                    currentParentTitle = text;
                    hasSubheading = true;
                    continue;
                }

                if (block.getType().equals(ContentBlock.TYPE_TABLE)) {
                    if (!currentChunk.isEmpty()) {
                        if (currentChunk.length() + text.length() <= maxChunkSize + subheadingBonus) {
                            currentChunk.append("\n\n").append(text);
                        } else {
                            if (currentChunk.length() >= minChunkSize) {
                                chunks.add(buildChunk(currentChunk.toString(), new ArrayList<>(currentHeadingPath),
                                        currentSectionLevel, currentParentTitle, hasSubheading));
                            }
                            currentChunk = new StringBuilder(text);
                            hasSubheading = false;
                        }
                    } else {
                        currentChunk.append(text);
                    }
                    continue;
                }

                if (currentChunk.length() + text.length() + 2 <= maxChunkSize + subheadingBonus) {
                    if (currentChunk.length() > 0) {
                        currentChunk.append("\n\n");
                    }
                    currentChunk.append(text);
                } else {
                    if (currentChunk.length() >= minChunkSize) {
                        chunks.add(buildChunk(currentChunk.toString(), new ArrayList<>(currentHeadingPath),
                                currentSectionLevel, currentParentTitle, hasSubheading));
                    }

                    if (text.length() > maxChunkSize) {
                        List<String> subChunks = splitBySentences(text, new ArrayList<>(currentHeadingPath),
                                currentSectionLevel, currentParentTitle);
                        if (!subChunks.isEmpty()) {
                            for (int i = 0; i < subChunks.size() - 1; i++) {
                                chunks.add(buildChunk(subChunks.get(i), new ArrayList<>(currentHeadingPath),
                                        currentSectionLevel, currentParentTitle, false));
                            }
                            currentChunk.append(subChunks.get(subChunks.size() - 1));
                        } else {
                            currentChunk = new StringBuilder(text);
                        }
                    } else {
                        currentChunk = new StringBuilder(text);
                    }
                    hasSubheading = false;
                }

                while (currentChunk.length() >= targetChunkSize + subheadingBonus) {
                    String part = currentChunk.toString();
                    int splitPos = findLastSentenceBoundary(part, targetChunkSize);
                    if (splitPos <= minChunkSize) {
                        splitPos = findLastSpaceBoundary(part, targetChunkSize);
                    }
                    if (splitPos <= minChunkSize) {
                        splitPos = targetChunkSize;
                    }
                    chunks.add(buildChunk(part.substring(0, splitPos), new ArrayList<>(currentHeadingPath),
                            currentSectionLevel, currentParentTitle, hasSubheading));
                    currentChunk = new StringBuilder(part.substring(splitPos).trim());
                    hasSubheading = false;
                }
            }
        }

        if (currentChunk.length() >= minChunkSize) {
            chunks.add(buildChunk(currentChunk.toString(), new ArrayList<>(currentHeadingPath),
                    currentSectionLevel, currentParentTitle, hasSubheading));
        }

        log.info("Semantic chunking complete: {} chunks produced", chunks.size());
        return chunks;
    }

    /**
     * 按句子边界将超长文本切分为不超过 maxChunkSize 的片段。
     * 用于处理单个段落超出硬上限的边界情况。
     */
    private List<String> splitBySentences(String text, List<String> headingPath,
                                          int sectionLevel, String parentTitle) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        String[] sentences = text.split("(?<=[。！？；.!?])\\s*");
        for (String sentence : sentences) {
            if (sentence.isBlank()) continue;
            if (current.length() + sentence.length() <= maxChunkSize) {
                current.append(sentence).append(" ");
            } else {
                if (current.length() > 0) {
                    parts.add(current.toString().trim());
                    current = new StringBuilder();
                }
                if (sentence.length() > maxChunkSize) {
                    int pos = 0;
                    while (pos < sentence.length()) {
                        int end = Math.min(pos + maxChunkSize, sentence.length());
                        parts.add(sentence.substring(pos, end));
                        pos = end;
                    }
                } else {
                    current.append(sentence).append(" ");
                }
            }
        }
        if (current.length() > 0) {
            parts.add(current.toString().trim());
        }
        return parts;
    }

    /**
     * 在文本截断范围内逆向搜索最后一个完整句子结束符位置。
     * 若找不到可用的句子边界（离截断点太近），则降级为按空格断词。
     */
    private int findLastSentenceBoundary(String text, int maxSize) {
        String truncated = text.substring(0, Math.min(text.length(), maxSize));
        int lastPos = -1;

        for (int i = truncated.length() - 1; i >= 0; i--) {
            char c = truncated.charAt(i);
            if ("。！？；.!?;".indexOf(c) >= 0) {
                lastPos = i + 1;
                break;
            }
        }

        if (lastPos > minChunkSize / 2) {
            return lastPos;
        }

        return findLastSpaceBoundary(text, maxSize);
    }

    /**
     * 按空格边界在文本截断范围内寻找最后一个可断词位置。
     * 作为句子边界断句失败时的降级策略。
     */
    private int findLastSpaceBoundary(String text, int maxSize) {
        String truncated = text.substring(0, Math.min(text.length(), maxSize));
        int lastSpace = truncated.lastIndexOf(' ');
        if (lastSpace > minChunkSize / 2) {
            return lastSpace;
        }
        return truncated.length();
    }

    /**
     * 构造单个 SemanticChunk。
     *
     * <p>标题路径以 "父标题 > 子标题 > ..." 形式拼接；
     * 含子标题标记时，有效上限扩大 subheadingBonus 字符；
     * 内容若超出有效上限则截断。
     */
    private SemanticChunk buildChunk(String text, List<String> headingPath,
                                      int sectionLevel, String parentTitle, boolean hasSubheading) {
        String chunkId = UUID.randomUUID().toString();
        String headingStr = String.join(" > ", headingPath);

        int effectiveMax = hasSubheading ? maxChunkSize + subheadingBonus : maxChunkSize;
        if (text.length() > effectiveMax) {
            text = text.substring(0, effectiveMax);
        }

        return SemanticChunk.builder()
                .chunkId(chunkId)
                .content(text.trim())
                .headingPath(headingStr)
                .sectionLevel(sectionLevel)
                .parentTitle(parentTitle)
                .metadata(null)
                .build();
    }
}
