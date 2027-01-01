package org.example.knowledgehub.ai.knowledge.search;

import cn.hutool.core.util.StrUtil;
import dev.langchain4j.model.embedding.EmbeddingModel;
import lombok.RequiredArgsConstructor;
import org.example.knowledgehub.ai.harness.capability.rag.KnowledgeRetriever;
import org.example.knowledgehub.ai.harness.capability.rag.RagSource;
import org.example.knowledgehub.ai.knowledge.RagConfig;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class QdrantKnowledgeRetriever implements KnowledgeRetriever {

    private final EmbeddingModel embeddings;
    private final RagConfig config;
    private final RestClient http = RestClient.create();

    /** 检索：使用现有向量空间查询 Qdrant 的分数和文本载荷。 */
    @Override
    public List<RagSource> retrieve(String query, int maxResults, double minScore) {
        // 沿用 HTTP 召回，避免 SDK 在结果缺少原始向量时尝试重算相似度。
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", embeddings.embed(query).content().vectorAsList());
        body.put("limit", maxResults);
        body.put("score_threshold", minScore);
        body.put("with_payload", true);
        body.put("with_vector", false);
        Map<?, ?> response = http.post().uri(queryUrl()).body(body).retrieve().body(Map.class);
        return toSources(response);
    }

    /** 定位：使用当前 Qdrant 配置构造集合的 HTTP 查询地址。 */
    private String queryUrl() {
        RagConfig.QdrantProperties qdrant = config.getQdrant();
        String host = qdrant.getHost();
        // 配置既接受带协议的地址，也接受单独的主机名。
        String baseUrl = host.startsWith("http://") || host.startsWith("https://") ? host : "http://" + host;
        return baseUrl + ":" + qdrant.getRestPort() + "/collections/" + qdrant.getCollectionName() + "/points/query";
    }

    /** 映射：将 Qdrant 返回的候选按原顺序还原为知识片段。 */
    private List<RagSource> toSources(Map<?, ?> response) {
        // 保留原查询对空响应和缺少候选的处理方式。
        if (response == null || !(response.get("result") instanceof Map<?, ?> result)
                || !(result.get("points") instanceof List<?> points)) {
            return List.of();
        }
        List<RagSource> sources = new ArrayList<>(points.size());
        for (Object item : points) {
            if (!(item instanceof Map<?, ?> point)) {
                continue;
            }
            // 载荷可能没有某些字段，管理端依然可以看到该候选及其分数。
            Map<?, ?> payload = point.get("payload") instanceof Map<?, ?> fields ? fields : Map.of();
            sources.add(new RagSource(String.valueOf(point.get("id")), toInteger(payload.get("chunkIndex")),
                    toLong(payload.get("documentId")), toText(payload.get("fileName")),
                    toText(payload.get("text_segment")), toScore(point.get("score"))));
        }
        return sources;
    }

    /** 转换：兼容载荷中以数字或字符串存储的文档 ID。 */
    private static Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && StrUtil.isNotBlank(text)) {
            return Long.parseLong(text);
        }
        return null;
    }

    /** 转换：兼容载荷中以数字或字符串存储的片段序号。 */
    private static Integer toInteger(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && StrUtil.isNotBlank(text)) {
            return Integer.parseInt(text);
        }
        return null;
    }

    /** 转换：读取候选分数并沿用缺省分数。 */
    private static double toScore(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text && StrUtil.isNotBlank(text)) {
            return Double.parseDouble(text);
        }
        return 0D;
    }

    /** 转换：保留缺失文本字段的空值语义。 */
    private static String toText(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
