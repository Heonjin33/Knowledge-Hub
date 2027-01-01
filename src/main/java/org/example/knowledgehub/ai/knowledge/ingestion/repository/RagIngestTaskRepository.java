package org.example.knowledgehub.ai.knowledge.ingestion.repository;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.model.entity.RagIngestTask;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;

/**
 * RAG 入库任务状态仓库。
 * <p>
 * 通过 Redis String 类型存储序列化后的任务状态，
 * key 格式为 {@code rag:ingest:task:{documentId}}，过期时间 24 小时。
 * 任务完成后保留 24 小时以供查询，超时自动淘汰。
 * <p>
 * 注意：由于 {@link #save} 和 {@link #findByDocumentId} 在异步线程（{@code @Async}）中被调用，
 * 而 Spring 的事务代理在异步线程中无法获取 Redis 连接，
 * 因此这里通过 {@link org.springframework.beans.factory.ObjectProvider} 注入原始的
 * {@link LettuceConnectionFactory}，并在每次操作前主动调用 {@code start()}。
 * ObjectProvider 在构造时延迟解析 bean，避免了循环依赖。
 */
@Repository
@Slf4j
public class RagIngestTaskRepository {

    private static final String KEY_PREFIX = "rag:ingest:task:";
    private static final Duration TTL = Duration.ofHours(24);

    private final ObjectProvider<LettuceConnectionFactory> connectionFactoryProvider;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RagIngestTaskRepository(
            ObjectProvider<LettuceConnectionFactory> connectionFactoryProvider,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper) {
        this.connectionFactoryProvider = connectionFactoryProvider;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    private String key(Long documentId) {
        return KEY_PREFIX + documentId;
    }

    /**
     * 保存或更新任务状态。
     */
    public void save(RagIngestTask task) {
        try {
            ensureConnectionStarted();
            String json = objectMapper.writeValueAsString(task);
            redisTemplate.opsForValue().set(key(task.getDocumentId()), json, TTL);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize RagIngestTask for document {}", task.getDocumentId(), e);
        }
    }

    /**
     * 查询任务状态，若不存在则返回 null。
     */
    public RagIngestTask findByDocumentId(Long documentId) {
        try {
            ensureConnectionStarted();
            String json = redisTemplate.opsForValue().get(key(documentId));
            if (StrUtil.isBlank(json)) {
                return null;
            }
            return objectMapper.readValue(json, RagIngestTask.class);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize RagIngestTask for document {}", documentId, e);
            return null;
        }
    }

    /**
     * 删除任务状态。
     */
    public void deleteByDocumentId(Long documentId) {
        ensureConnectionStarted();
        redisTemplate.delete(key(documentId));
    }

    /**
     * 确保 Redis 连接工厂已启动。
     * <p>
     * 在异步线程中，Spring 的事务代理无法正确管理连接生命周期，
     * 导致 {@code LettuceConnectionFactory} 处于 STOPPED 状态。
     * 每次操作前显式调用 {@code start()} 可绕过此限制。
     */
    private void ensureConnectionStarted() {
        LettuceConnectionFactory factory = connectionFactoryProvider.getObject();
        if (!factory.isRunning()) {
            factory.start();
        }
    }
}
