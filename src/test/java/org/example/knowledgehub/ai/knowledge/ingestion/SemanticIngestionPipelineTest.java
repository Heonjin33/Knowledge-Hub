package org.example.knowledgehub.ai.knowledge.ingestion;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.ai.knowledge.ingestion.annotation.ChunkMetadataAnnotator;
import org.example.knowledgehub.ai.knowledge.ingestion.chunking.SemanticChunker;
import org.example.knowledgehub.ai.knowledge.ingestion.model.SemanticChunk;
import org.example.knowledgehub.ai.knowledge.ingestion.model.StructuredDocument;
import org.example.knowledgehub.ai.knowledge.ingestion.parser.AcademicDocumentParser;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RAG 语义入库流水线端到端测试。
 *
 * <p>覆盖三个核心组件的集成行为：
 * <ol>
 *   <li>{@link AcademicDocumentParser} — DOCX 结构化解析</li>
 *   <li>{@link SemanticChunker} — 基于语义边界的文档分块</li>
 *   <li>{@link ChunkMetadataAnnotator} — LLM 元数据自动标注</li>
 * </ol>
 *
 * <p>测试顺序由 {@code @Order} 保证，按流水线顺序执行。
 * Phase 4 和端到端测试使用真实 LLM（DeepSeek），会产生实际 API 调用费用。
 */
@SpringBootTest
@Slf4j
@TestPropertySource(properties = {
        "rag.chunker.min-size=100",
        "rag.chunker.target-size=800",
        "rag.chunker.max-size=1500",
        "rag.chunker.subheading-bonus=200",
        "rag.annotation.batch-size=3"
})
@DisplayName("RAG 语义入库流水线测试 - 真实文档")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SemanticIngestionPipelineTest {

    /**
     * 真实测试文档路径（管理员上传的 writer.docx）。
     * 流水线测试均基于此真实文档验证。
     */
    private static final Path REAL_DOCX_PATH = Path.of("src/main/resources/documents/writer.docx");
    /**
     * 端到端测试的输出目录，存放生成的 chunk 报告 TXT 文件。
     */
    private static final Path OUTPUT_DIR = Path.of("src/test/resources/rag/output");
    /**
     * 报告文件名时间戳格式：yyyyMMdd_HHmmss。
     */
    private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    @Resource
    private AcademicDocumentParser academicDocumentParser;

    @Resource
    private SemanticChunker semanticChunker;

    @Resource
    private ChunkMetadataAnnotator chunkMetadataAnnotator;

    /**
     * Phase 1: 验证 AcademicDocumentParser 能正确解析真实 DOCX 的标题层级和内容块。
     * 检查项：文档标题、章节数量、非空 blocks。
     */
    @Test
    @Order(1)
    @DisplayName("Phase 1: AcademicDocumentParser - 解析真实 DOCX 结构")
    void testAcademicDocumentParser() {
        log.info("========== Phase 1: Document Parsing Test (真实文档) ==========");
        log.info("测试文件: {}", REAL_DOCX_PATH.toAbsolutePath());

        assertTrue(Files.exists(REAL_DOCX_PATH), "测试文件不存在: " + REAL_DOCX_PATH);

        StructuredDocument doc = academicDocumentParser.parseDocx(REAL_DOCX_PATH);

        assertNotNull(doc, "解析结果不应为空");
        assertNotNull(doc.getTitle(), "文档标题不应为空");
        assertNotNull(doc.getSections(), "章节列表对象不应为空");
        assertFalse(doc.getSections().isEmpty(), "章节列表不应为空");

        log.info("文档标题: {}", doc.getTitle());
        log.info("章节数量: {}", doc.getSections().size());
        int totalBlocks = doc.getSections().stream()
                .mapToInt(s -> s.getBlocks() != null ? s.getBlocks().size() : 0)
                .sum();
        log.info("总内容块数: {}", totalBlocks);

        for (int i = 0; i < doc.getSections().size(); i++) {
            var section = doc.getSections().get(i);
            int blockCount = section.getBlocks() != null ? section.getBlocks().size() : 0;
            log.info("  Section[{}]: level={}, heading='{}', blocks={}",
                    i, section.getLevel(),
                    section.getHeading() != null ? section.getHeading() : "(无标题)",
                    blockCount);

            if (section.getBlocks() != null) {
                for (int j = 0; j < section.getBlocks().size(); j++) {
                    var block = section.getBlocks().get(j);
                    String preview = block.getContent().length() > 80
                            ? block.getContent().substring(0, 80) + "..."
                            : block.getContent();
                    log.info("    Block[{}]: type={}, preview='{}'", j, block.getType(), preview);
                }
            }
        }

        log.info("========== Phase 1 PASSED ==========\n");
    }

    /**
     * Phase 3: 验证 SemanticChunker 的分块质量。
     * 检查每个 chunk 的 ID、内容长度（50-1800 字符）、标题路径等属性。
     */
    @Test
    @Order(2)
    @DisplayName("Phase 3: SemanticChunker - 语义分块（真实文档）")
    void testSemanticChunker() {
        log.info("========== Phase 3: Semantic Chunking Test (真实文档) ==========");

        StructuredDocument doc = academicDocumentParser.parseDocx(REAL_DOCX_PATH);
        List<SemanticChunk> chunks = semanticChunker.chunk(doc);

        assertNotNull(chunks, "分块结果不应为空");
        assertFalse(chunks.isEmpty(), "分块结果不应为空列表");

        log.info("语义分块总数: {}", chunks.size());

        for (int i = 0; i < chunks.size(); i++) {
            SemanticChunk chunk = chunks.get(i);
            log.info("");
            log.info("===== Chunk[{}] =====", i);
            log.info("chunkId: {}", chunk.getChunkId());
            log.info("headingPath: {}", chunk.getHeadingPath());
            log.info("sectionLevel: {}", chunk.getSectionLevel());
            log.info("parentTitle: {}", chunk.getParentTitle());
            log.info("contentLength: {} chars", chunk.getContent().length());
            log.info("contentPreview:\n{}",
                    chunk.getContent().substring(0, Math.min(400, chunk.getContent().length())));
            log.info("===== End Chunk[{}] =====", i);
        }

        for (int i = 0; i < chunks.size(); i++) {
            SemanticChunk chunk = chunks.get(i);
            assertNotNull(chunk.getChunkId(), "Chunk[" + i + "] 应有 chunkId");
            assertNotNull(chunk.getContent(), "Chunk[" + i + "] 应有 content");
            assertTrue(chunk.getContent().length() >= 50,
                    "Chunk[" + i + "] 内容长度应 >= 50，实际: " + chunk.getContent().length());
            assertTrue(chunk.getContent().length() <= 1800,
                    "Chunk[" + i + "] 内容长度应 <= 1800，实际: " + chunk.getContent().length());
        }

        log.info("========== Phase 3 PASSED ==========\n");
    }

    /**
     * Phase 4: 验证 ChunkMetadataAnnotator 能正确调用 LLM 并解析返回的元数据。
     * 取前 2 个 chunk 标注以控制 API 调用次数。
     * 检查标注后 content 以【摘要】开头且包含【关键词】。
     */
    @Test
    @Order(3)
    @DisplayName("Phase 4: ChunkMetadataAnnotator - LLM 元数据标注（真实文档）")
    void testChunkMetadataAnnotator() {
        log.info("========== Phase 4: LLM Metadata Annotation Test (真实文档) ==========");

        StructuredDocument doc = academicDocumentParser.parseDocx(REAL_DOCX_PATH);
        List<SemanticChunk> rawChunks = semanticChunker.chunk(doc);

        assertFalse(rawChunks.isEmpty(), "分块不应为空");

        // 取前 2 个 chunk 标注，避免过多 API 调用
        List<SemanticChunk> chunksToAnnotate = rawChunks.size() > 2
                ? rawChunks.subList(0, 2)
                : rawChunks;

        log.info("待标注 chunks 数量: {}", chunksToAnnotate.size());
        for (int i = 0; i < chunksToAnnotate.size(); i++) {
            SemanticChunk chunk = chunksToAnnotate.get(i);
            String preview = chunk.getContent().length() > 150
                    ? chunk.getContent().substring(0, 150) + "..."
                    : chunk.getContent();
            log.info("  Chunk[{}]: {} chars, preview='{}'", i, chunk.getContent().length(), preview);
        }

        List<SemanticChunk> annotated = chunkMetadataAnnotator.annotate(chunksToAnnotate);

        assertNotNull(annotated, "标注结果不应为空");
        assertEquals(chunksToAnnotate.size(), annotated.size(),
                "标注后数量应与标注前一致");

        log.info("");
        log.info("========== LLM 标注后的每个 Chunk ==========");

        for (int i = 0; i < annotated.size(); i++) {
            SemanticChunk chunk = annotated.get(i);

            assertNotNull(chunk.getMetadata(), "Chunk[" + i + "] 应有 metadata");
            assertTrue(chunk.getContent().startsWith("【摘要】"),
                    "Chunk[" + i + "] 标注后的 content 应以【摘要】开头");
            assertTrue(chunk.getContent().contains("【关键词】"),
                    "Chunk[" + i + "] 标注后的 content 应包含【关键词】");

            Map<String, String> meta = chunk.getMetadata();
            String topic = meta.getOrDefault("topic", "");
            String intent = meta.getOrDefault("intent", "");
            String difficulty = meta.getOrDefault("difficulty", "");
            String keywords = meta.getOrDefault("keywords", "");
            String summary = meta.getOrDefault("summary", "");

            log.info("");
            log.info("===== Annotated Chunk[{}] =====", i);
            log.info("topic: {}", topic);
            log.info("intent: {}", intent);
            log.info("difficulty: {}", difficulty);
            log.info("keywords: {}", keywords);
            log.info("summary: {}", summary);
            log.info("contentLength: {} (after LLM annotation)", chunk.getContent().length());
            log.info("");
            log.info("--- Full content after LLM annotation ---");
            log.info(chunk.getContent());
            log.info("--- End content ---");
            log.info("===== End Annotated Chunk[{}] =====", i);

            assertNotNull(topic, "topic 不应为空");
            assertFalse(topic.isBlank(), "topic 不应为空字符串，实际: '" + topic + "'");
            assertNotNull(intent, "intent 不应为空");
            assertFalse(intent.isBlank(), "intent 不应为空字符串");
            assertNotNull(difficulty, "difficulty 不应为空");
            assertFalse(difficulty.isBlank(), "difficulty 不应为空字符串");
        }

        log.info("");
        log.info("========== Phase 4 PASSED ==========\n");
    }

    /**
     * 端到端流水线测试：解析 -> 分块 -> LLM 标注 -> 输出可读 TXT 报告。
     *
     * <p>对所有 chunk 执行完整流水线，将标注结果写入
     * {@code src/test/resources/rag/output/rag_chunks_{timestamp}.txt}。
     * 报告包含每个 chunk 的元数据（topic、intent、keywords、summary）
     * 和完整正文内容，供人工审查分块质量和标注效果。
     *
     * @throws IOException 写文件失败时抛出
     */
    @Test
    @Order(4)
    @DisplayName("端到端: 完整流水线并输出可读文件")
    void testEndToEndPipeline() throws IOException {
        log.info("========== End-to-End Pipeline Test (真实文档) ==========");

        StructuredDocument doc = academicDocumentParser.parseDocx(REAL_DOCX_PATH);
        log.info("Step 1 - Parsed: title='{}', sections={}", doc.getTitle(), doc.getSections().size());

        List<SemanticChunk> rawChunks = semanticChunker.chunk(doc);
        log.info("Step 2 - Chunked: {} semantic chunks", rawChunks.size());

        // 对所有 chunk 进行 LLM 元数据标注
        List<SemanticChunk> annotatedOutput = chunkMetadataAnnotator.annotate(rawChunks);
        log.info("Step 3 - Annotated all {} chunks", annotatedOutput.size());

        // ========== 输出到可读 TXT 文件 ==========
        Files.createDirectories(OUTPUT_DIR);
        String timestamp = LocalDateTime.now().format(FILE_DATE_FMT);
        Path outputFile = OUTPUT_DIR.resolve("rag_chunks_" + timestamp + ".txt");

        StringBuilder sb = new StringBuilder();
        String separator = "=".repeat(80);
        String dash = "-".repeat(80);

        sb.append(separator).append("\n");
        sb.append("RAG 知识入库 Chunk 报告\n");
        sb.append("生成时间: ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        sb.append("源文档: ").append(REAL_DOCX_PATH.toAbsolutePath()).append("\n");
        sb.append("文档标题: ").append(doc.getTitle()).append("\n");
        sb.append("原始章节数: ").append(doc.getSections().size()).append("\n");
        sb.append("语义块总数: ").append(rawChunks.size()).append("\n");
        sb.append("LLM 标注块数: ").append(annotatedOutput.size()).append("\n");
        sb.append("LLM 模型: deepseek-v4-flash\n");
        sb.append(separator).append("\n\n");

        for (int i = 0; i < annotatedOutput.size(); i++) {
            SemanticChunk chunk = annotatedOutput.get(i);
            Map<String, String> meta = chunk.getMetadata();

            sb.append(dash).append("\n");
            sb.append("Chunk #").append(i + 1).append(" / ").append(annotatedOutput.size()).append("\n");
            sb.append(dash).append("\n");

            // 元数据区域
            sb.append("【Chunk ID】    ").append(chunk.getChunkId()).append("\n");
            sb.append("【Heading Path】 ").append(chunk.getHeadingPath()).append("\n");
            sb.append("【Section Lv】   ").append(chunk.getSectionLevel()).append("\n");
            sb.append("【Parent Title】 ").append(chunk.getParentTitle()).append("\n");
            sb.append("【Content Len】  ").append(chunk.getContent().length()).append(" 字符\n");

            if (meta != null && !meta.isEmpty()) {
                sb.append("【Topic】       ").append(meta.getOrDefault("topic", "-")).append("\n");
                sb.append("【Intent】      ").append(meta.getOrDefault("intent", "-")).append("\n");
                sb.append("【Difficulty】   ").append(meta.getOrDefault("difficulty", "-")).append("\n");
                sb.append("【Keywords】    ").append(meta.getOrDefault("keywords", "-")).append("\n");
                sb.append("【Summary】\n   ").append(meta.getOrDefault("summary", "-")).append("\n");
            } else {
                sb.append("【Topic】       (未标注)\n");
                sb.append("【Intent】      (未标注)\n");
                sb.append("【Difficulty】   (未标注)\n");
                sb.append("【Keywords】    (未标注)\n");
                sb.append("【Summary】\n   (未标注)\n");
            }

            sb.append(dash).append("\n");
            sb.append("【正文内容】\n");
            sb.append(chunk.getContent());
            sb.append("\n");
            sb.append(separator).append("\n\n");
        }

        sb.append("\n=== 报告结束 ===\n");

        Files.writeString(outputFile, sb.toString(), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

        log.info("");
        log.info("========== 知识入库 Chunk 报告已生成 ==========");
        log.info("文件路径: {}", outputFile.toAbsolutePath());
        log.info("总 Chunk 数: {}", annotatedOutput.size());
        log.info("========== End-to-End PASSED ==========");

        // 断言验证
        for (SemanticChunk chunk : annotatedOutput) {
            if (chunk.getMetadata() != null && !chunk.getMetadata().isEmpty()) {
                assertTrue(chunk.getContent().startsWith("【摘要】"),
                        "LLM 标注后的 content 应以【摘要】开头");
                assertTrue(chunk.getContent().contains("【关键词】"),
                        "LLM 标注后的 content 应包含【关键词】");
            }
        }
    }
}
