package org.example.knowledgehub.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingStore;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.ai.rag.annotation.ChunkMetadataAnnotator;
import org.example.knowledgehub.ai.rag.chunking.SemanticChunker;
import org.example.knowledgehub.ai.rag.model.SemanticChunk;
import org.example.knowledgehub.ai.rag.model.StructuredDocument;
import org.example.knowledgehub.ai.rag.parser.AcademicDocumentParser;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.ai.config.RagConfig;
import org.example.knowledgehub.mapper.RagDocumentMapper;
import org.example.knowledgehub.model.dto.rag.RagSearchTestRequest;
import org.example.knowledgehub.model.entity.RagDocument;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.rag.RagDocumentVO;
import org.example.knowledgehub.model.vo.rag.RagSearchMatchVO;
import org.example.knowledgehub.service.RagDocumentService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * RAG 知识文档服务实现。
 * <p>
 * 负责把管理员上传的 docx 文档保存到本地、解析切片、调用 embedding 模型生成向量，
 * 并将向量和文本片段写入 Qdrant，供后续 AI 对话检索使用。
 */
@Service
@Slf4j
public class RagDocumentServiceImpl extends ServiceImpl<RagDocumentMapper, RagDocument>
        implements RagDocumentService {

    /**
     * 管理员上传的 RAG 知识文档保存目录。
     */
    private static final Path STORAGE_DIR = Path.of("src/main/resources/documents/rag");

    /**
     * 单个知识文档最大允许 20MB。
     */
    private static final int MAX_FILE_SIZE = 20 * 1024 * 1024;

    /**
     * 阿里云百炼 OpenAI 兼容 embedding 接口限制单次最多 10 条文本。
     */
    private static final int EMBEDDING_BATCH_SIZE = 10;

    /**
     * 文档已上传但尚未入库。
     */
    private static final int STATUS_UPLOADED = 0;

    /**
     * 文档已完成向量入库。
     */
    private static final int STATUS_INGESTED = 1;

    /**
     * 文档入库失败。
     */
    private static final int STATUS_FAILED = 2;

    /**
     * 文档正在入库。
     */
    private static final int STATUS_INGESTING = 3;

    @Resource
    private EmbeddingModel embeddingModel;

    @Resource
    private EmbeddingStore<TextSegment> embeddingStore;

    @Resource
    private RagConfig ragConfig;

    @Resource
    private AcademicDocumentParser academicDocumentParser;

    @Resource
    private SemanticChunker semanticChunker;

    @Resource
    private ChunkMetadataAnnotator chunkMetadataAnnotator;

    /**
     * 上传知识文档。
     * <p>
     * 该方法只负责保存原始 docx 文件和数据库记录，不会立即写入向量库。
     *
     * @param file      管理员上传的 docx 文件
     * @param loginUser 当前登录管理员
     * @return 上传后的知识文档信息
     */
    @Override
    public RagDocumentVO uploadDocument(MultipartFile file, User loginUser) {
        ThrowUtils.throwIf(file == null || file.isEmpty(), ErrorCode.PARAMS_ERROR, "请选择知识文档");
        ThrowUtils.throwIf(loginUser == null || loginUser.getId() == null, ErrorCode.NOT_LOGIN_ERROR);
        ThrowUtils.throwIf(file.getSize() > MAX_FILE_SIZE, ErrorCode.PARAMS_ERROR, "知识文档不能超过 20MB");

        String originalName = file.getOriginalFilename();
        ThrowUtils.throwIf(StrUtil.isBlank(originalName), ErrorCode.PARAMS_ERROR, "文件名不能为空");
        String fileType = getFileType(originalName);
        ThrowUtils.throwIf(!"docx".equals(fileType), ErrorCode.PARAMS_ERROR, "当前仅支持 docx 知识文档");

        try {
            // 使用 UUID 文件名保存，避免不同管理员上传同名文件时互相覆盖。
            Files.createDirectories(STORAGE_DIR);
            String savedName = UUID.randomUUID() + "." + fileType;
            Path savedPath = STORAGE_DIR.resolve(savedName).normalize();

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, savedPath, StandardCopyOption.REPLACE_EXISTING);
            }

            LocalDateTime now = LocalDateTime.now();
            RagDocument document = new RagDocument();
            document.setFileName(savedName);
            document.setOriginalName(originalName);
            document.setFilePath(savedPath.toString());
            document.setFileType(fileType);
            document.setFileSize(file.getSize());
            document.setStatus(STATUS_UPLOADED);
            document.setSegmentCount(0);
            document.setVectorCount(0);
            document.setCreatedBy(loginUser.getId());
            document.setCreateTime(now);
            document.setUpdateTime(now);
            document.setIsDelete(0);

            boolean saved = this.save(document);
            ThrowUtils.throwIf(!saved, ErrorCode.OPERATION_ERROR, "知识文档保存失败");
            return toVO(document);
        } catch (IOException e) {
            log.error("Failed to upload RAG document", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "知识文档上传失败");
        }
    }

    /**
     * 查询所有知识文档，按上传时间倒序展示。
     *
     * @return 知识文档列表
     */
    @Override
    public List<RagDocumentVO> listDocuments() {
        return this.list(new QueryWrapper<RagDocument>().orderByDesc("create_time"))
                .stream()
                .map(this::toVO)
                .toList();
    }

    /**
     * 将指定知识文档写入 Qdrant 向量库。
     * <p>
     * 核心流程：读取 docx -> 文档切片 -> 补充 metadata -> 分批 embedding -> 写入 Qdrant。
     *
     * @param documentId 知识文档 ID
     * @return 入库后的知识文档信息
     */
    @Override
    public RagDocumentVO ingestDocument(Long documentId) {
        ThrowUtils.throwIf(documentId == null || documentId <= 0, ErrorCode.PARAMS_ERROR);
        RagDocument ragDocument = this.getById(documentId);
        ThrowUtils.throwIf(ragDocument == null, ErrorCode.NOT_FOUND_ERROR, "知识文档不存在");
        ThrowUtils.throwIf(Integer.valueOf(STATUS_INGESTING).equals(ragDocument.getStatus()),
                ErrorCode.OPERATION_ERROR, "知识文档正在入库");
        ThrowUtils.throwIf(Integer.valueOf(STATUS_INGESTED).equals(ragDocument.getStatus()),
                ErrorCode.OPERATION_ERROR, "知识文档已入库，请勿重复入库");

        updateStatus(documentId, STATUS_INGESTING, null, ragDocument.getSegmentCount(), ragDocument.getVectorCount());

        try {
            Path filePath = Path.of(ragDocument.getFilePath());
            ThrowUtils.throwIf(!Files.exists(filePath), ErrorCode.NOT_FOUND_ERROR, "知识文档文件不存在");

            // 步骤1: 使用 AcademicDocumentParser 解析 DOCX，保留文档结构。
            StructuredDocument structuredDoc = academicDocumentParser.parseDocx(filePath);
            log.info("Parsed document '{}': {} sections, {} blocks",
                    ragDocument.getOriginalName(),
                    structuredDoc.getSections().size(),
                    structuredDoc.allBlocks().size());

            // 步骤2: 使用 SemanticChunker 按语义边界分块。
            List<SemanticChunk> rawChunks = semanticChunker.chunk(structuredDoc);
            log.info("Split into {} semantic chunks", rawChunks.size());

            // 步骤3: 使用 ChunkMetadataAnnotator 调用 LLM 标注元数据，
            // 标注后的 chunk.content 追加【摘要】和【关键词】前缀。
            List<SemanticChunk> annotatedChunks = chunkMetadataAnnotator.annotate(rawChunks);
            log.info("LLM annotation complete: {} chunks annotated", annotatedChunks.size());

            // 将 SemanticChunk 转换为 LangChain4j TextSegment 以复用 embedding 流水线。
            List<TextSegment> segments = toTextSegments(annotatedChunks, ragDocument);

            log.info("RAG document {} split into {} segments", documentId, segments.size());
            int vectorCount = 0;
            for (int batchStart = 0; batchStart < segments.size(); batchStart += EMBEDDING_BATCH_SIZE) {
                int batchEnd = Math.min(batchStart + EMBEDDING_BATCH_SIZE, segments.size());
                List<TextSegment> batch = segments.subList(batchStart, batchEnd);

                // 分批调用 embedding，避免超过阿里云百炼接口每批 10 条文本的限制。
                List<Embedding> embeddings = embeddingModel.embedAll(batch).content();

                // 使用稳定 point ID，失败后重试同一文档同一切片会覆盖同一个向量，减少重复数据。
                final int finalBatchStart = batchStart;
                List<String> ids = batch.stream()
                        .map(segment -> buildEmbeddingId(documentId, finalBatchStart + batch.indexOf(segment)))
                        .toList();
                embeddingStore.addAll(ids, embeddings, batch);

                vectorCount += embeddings.size();
                log.info("Ingested RAG document {} segments: {}/{}", documentId, batchEnd, segments.size());
            }

            RagDocument update = new RagDocument();
            update.setId(documentId);
            update.setStatus(STATUS_INGESTED);
            update.setSegmentCount(segments.size());
            update.setVectorCount(vectorCount);
            update.setErrorMessage(null);
            update.setUpdateTime(LocalDateTime.now());
            this.updateById(update);
            return toVO(this.getById(documentId));
        } catch (Exception e) {
            // 入库失败时记录失败状态和错误信息，管理员可在前端直接看到原因。
            log.error("Failed to ingest RAG document: {}", documentId, e);
            String message = StrUtil.maxLength(e.getMessage(), 500);
            updateStatus(documentId, STATUS_FAILED, message, 0, 0);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "知识文档入库失败：" + message);
        }
    }

    /**
     * 测试知识库召回效果。
     * <p>
     * 该方法只做向量检索，不调用大模型，方便管理员判断知识库是否能召回正确片段。
     *
     * @param request 召回测试请求
     * @return 召回片段列表
     */
    @Override
    public List<RagSearchMatchVO> searchTest(RagSearchTestRequest request) {
        ThrowUtils.throwIf(request == null || StrUtil.isBlank(request.getQuery()), ErrorCode.PARAMS_ERROR, "请输入测试问题");

        int maxResults = request.getMaxResults() == null ? 5 : Math.max(1, Math.min(request.getMaxResults(), 20));
        double minScore = request.getMinScore() == null ? 0.65 : Math.max(0, Math.min(request.getMinScore(), 1));

        // 先将测试问题向量化，再用同一套 embedding 空间到 Qdrant 中搜索相似片段。
        Embedding queryEmbedding = embeddingModel.embed(request.getQuery()).content();

        /*
         * 这里不直接调用 LangChain4j 的 QdrantEmbeddingStore.search。
         * 当前版本的适配器会要求 Qdrant 返回向量并在本地重新计算 cosine 分数；
         * 某些 Qdrant 返回结果中 vector 为空时会触发 “0 维向量 vs 1024 维向量” 的异常。
         * 召回测试只需要查看 Qdrant 的 score 和 payload，因此直接调用 Qdrant HTTP 搜索接口更稳。
         */
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("vector", queryEmbedding.vectorAsList());
        body.put("limit", maxResults);
        body.put("score_threshold", minScore);
        body.put("with_payload", true);
        body.put("with_vector", false);

        Map<?, ?> response = RestClient.create()
                .post()
                .uri(qdrantSearchUrl())
                .body(body)
                .retrieve()
                .body(Map.class);

        return toSearchMatchVOList(response);
    }

    /**
     * 将 LLM 标注后的 SemanticChunk 列表转换为 LangChain4j TextSegment 列表，
     * 附加 documentId、fileName、chunkIndex 以及语义元数据（topic、intent 等）到 metadata 中。
     * 这些元数据会在入库时随向量一起存入 Qdrant payload。
     *
     * @param annotatedChunks 已标注的 SemanticChunk 列表
     * @param document       知识文档记录
     * @return LangChain4j TextSegment 列表
     */
    private List<TextSegment> toTextSegments(List<SemanticChunk> annotatedChunks, RagDocument document) {
        List<TextSegment> result = new ArrayList<>(annotatedChunks.size());
        for (int i = 0; i < annotatedChunks.size(); i++) {
            SemanticChunk chunk = annotatedChunks.get(i);

            // 构建完整的 metadata map：基础字段 + LLM 标注字段（加 meta_ 前缀）。
            Map<String, String> metadataMap = new LinkedHashMap<>();
            metadataMap.put("documentId", String.valueOf(document.getId()));
            metadataMap.put("fileName", document.getOriginalName());
            metadataMap.put("chunkIndex", String.valueOf(i));
            metadataMap.put("chunkId", chunk.getChunkId() != null ? chunk.getChunkId() : "");
            metadataMap.put("headingPath", chunk.getHeadingPath() != null ? chunk.getHeadingPath() : "");
            metadataMap.put("parentTitle", chunk.getParentTitle() != null ? chunk.getParentTitle() : "");

            if (chunk.getMetadata() != null && !chunk.getMetadata().isEmpty()) {
                chunk.getMetadata().forEach((key, value) -> metadataMap.put("meta_" + key, value));
            }

            Metadata metadata = Metadata.from(metadataMap);
            String text = document.getOriginalName() + "\n" + chunk.getContent();
            result.add(TextSegment.from(text, metadata));
        }
        return result;
    }

    /**
     * 构建稳定的 Qdrant point ID。
     * <p>
     * 由 documentId + chunkIndex 生成 UUID，同一文档同一切片重复入库时 ID 不变。
     */
    private String buildEmbeddingId(Long documentId, Integer chunkIndex) {
        String key = "rag-document:" + documentId + ":" + chunkIndex;
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
    }

    /**
     * 更新知识文档入库状态。
     */
    private void updateStatus(Long documentId, Integer status, String errorMessage, Integer segmentCount, Integer vectorCount) {
        RagDocument update = new RagDocument();
        update.setId(documentId);
        update.setStatus(status);
        update.setErrorMessage(errorMessage);
        update.setSegmentCount(segmentCount);
        update.setVectorCount(vectorCount);
        update.setUpdateTime(LocalDateTime.now());
        this.updateById(update);
    }

    /**
     * 构建 Qdrant HTTP 搜索接口地址。
     */
    private String qdrantSearchUrl() {
        RagConfig.QdrantProperties qdrant = ragConfig.getQdrant();
        String host = qdrant.getHost();
        if (host.startsWith("http://") || host.startsWith("https://")) {
            return host + ":" + qdrant.getRestPort()
                    + "/collections/" + qdrant.getCollectionName() + "/points/search";
        }
        return "http://" + host + ":" + qdrant.getRestPort()
                + "/collections/" + qdrant.getCollectionName() + "/points/search";
    }

    /**
     * 将 Qdrant HTTP 搜索响应转换为前端展示对象列表。
     */
    @SuppressWarnings("unchecked")
    private List<RagSearchMatchVO> toSearchMatchVOList(Map<?, ?> response) {
        if (response == null || !(response.get("result") instanceof List<?> results)) {
            return List.of();
        }

        List<RagSearchMatchVO> matches = new ArrayList<>(results.size());
        for (Object item : results) {
            if (!(item instanceof Map<?, ?> point)) {
                continue;
            }
            Map<String, Object> payload = point.get("payload") instanceof Map<?, ?> payloadMap
                    ? (Map<String, Object>) payloadMap
                    : Map.of();

            RagSearchMatchVO vo = new RagSearchMatchVO();
            vo.setEmbeddingId(String.valueOf(point.get("id")));
            vo.setScore(toDouble(point.get("score")));
            vo.setText(toStringValue(payload.get("text_segment")));
            vo.setDocumentId(toLong(payload.get("documentId")));
            vo.setFileName(toStringValue(payload.get("fileName")));
            vo.setChunkIndex(toInteger(payload.get("chunkIndex")));
            matches.add(vo);
        }
        return matches;
    }

    /**
     * 将 Qdrant payload 中的数值转换为 Long。
     */
    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String string && StrUtil.isNotBlank(string)) {
            return Long.parseLong(string);
        }
        return null;
    }

    /**
     * 将 Qdrant payload 中的数值转换为 Integer。
     */
    private Integer toInteger(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String string && StrUtil.isNotBlank(string)) {
            return Integer.parseInt(string);
        }
        return null;
    }

    /**
     * 将 Qdrant 返回的分数转换为 Double。
     */
    private Double toDouble(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String string && StrUtil.isNotBlank(string)) {
            return Double.parseDouble(string);
        }
        return 0D;
    }

    /**
     * 将 Qdrant payload 中的文本值转换为字符串。
     */
    private String toStringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 将 LangChain4j 的召回结果转换为前端展示对象。
     */
    private RagSearchMatchVO toSearchMatchVO(EmbeddingMatch<TextSegment> match) {
        TextSegment segment = match.embedded();
        Metadata metadata = segment.metadata();

        RagSearchMatchVO vo = new RagSearchMatchVO();
        vo.setEmbeddingId(match.embeddingId());
        vo.setScore(match.score());
        vo.setText(segment.text());
        vo.setDocumentId(metadata.getLong("documentId"));
        vo.setFileName(metadata.getString("fileName"));
        vo.setChunkIndex(metadata.getInteger("chunkIndex"));
        return vo;
    }

    /**
     * 将知识文档实体转换为前端展示对象。
     */
    private RagDocumentVO toVO(RagDocument document) {
        RagDocumentVO vo = new RagDocumentVO();
        BeanUtils.copyProperties(document, vo);
        return vo;
    }

    /**
     * 获取文件扩展名。
     */
    private String getFileType(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dotIndex + 1).toLowerCase();
    }
}
