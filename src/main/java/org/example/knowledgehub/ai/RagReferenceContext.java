package org.example.knowledgehub.ai;

import cn.hutool.json.JSONUtil;
import org.example.knowledgehub.model.vo.rag.RagSearchMatchVO;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * RAG 引用上下文。
 * <p>
 * AI 对话是流式返回的：知识检索发生在模型调用前，AI 消息入库发生在流式输出完成后。
 * 该组件用于在这两个阶段之间暂存“本轮问题召回到的引用片段”，只服务于后端落库，
 * 不会把引用信息推送给前端，也不会改变现有接口响应结构。
 */
@Component
public class RagReferenceContext {

    /**
     * 使用问题文本作为临时 key 保存引用信息。
     * 同一个问题可能并发出现，因此 value 使用队列，保存完成后按先进先出取走。
     */
    private final Map<String, ConcurrentLinkedQueue<String>> referenceDocsCache = new ConcurrentHashMap<>();

    /**
     * 记录本轮问题召回到的引用片段。
     *
     * @param query   用户原始问题
     * @param matches 向量库召回结果
     */
    public void record(String query, List<RagSearchMatchVO> matches) {
        if (query == null || query.isBlank() || matches == null || matches.isEmpty()) {
            return;
        }

        List<Map<String, Object>> referenceDocs = matches.stream()
                // 只有真正带有片段文本的召回结果才写入引用，避免空 payload 污染数据库。
                .filter(match -> match.getText() != null && !match.getText().isBlank())
                .map(this::toReferenceDoc)
                .toList();
        if (referenceDocs.isEmpty()) {
            return;
        }

        String referenceDocsJson = JSONUtil.toJsonStr(referenceDocs);
        referenceDocsCache
                .computeIfAbsent(query, key -> new ConcurrentLinkedQueue<>())
                .add(referenceDocsJson);
    }

    /**
     * 取出并清理本轮问题对应的引用 JSON。
     *
     * @param query 用户原始问题
     * @return JSON 数组字符串；如果本轮没有引用，则返回 null
     */
    public String poll(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }

        ConcurrentLinkedQueue<String> queue = referenceDocsCache.get(query);
        if (queue == null) {
            return null;
        }

        String referenceDocsJson = queue.poll();
        if (queue.isEmpty()) {
            referenceDocsCache.remove(query, queue);
        }
        return referenceDocsJson;
    }

    /**
     * 转换为 chat_message.reference_docs 字段存储的 JSON 对象结构。
     * 字段命名参考 AI 对话设计文档中的 references 结构，同时保留 embeddingId 方便排查向量库数据。
     *
     * @param match 单条召回结果
     * @return 可序列化为 JSON 的引用对象
     */
    private Map<String, Object> toReferenceDoc(RagSearchMatchVO match) {
        Map<String, Object> referenceDoc = new LinkedHashMap<>();
        referenceDoc.put("embeddingId", match.getEmbeddingId());
        referenceDoc.put("chunkId", match.getChunkIndex());
        referenceDoc.put("documentId", match.getDocumentId());
        referenceDoc.put("documentTitle", match.getFileName());
        referenceDoc.put("content", match.getText());
        referenceDoc.put("score", match.getScore());
        return referenceDoc;
    }
}
