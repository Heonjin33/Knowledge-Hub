package org.example.knowledgehub.model.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * RAG 知识文档入库任务。
 * <p>
 * 通过 Redis 存储序列化后的任务状态，key 格式为 {@code rag:ingest:task:{documentId}}。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RagIngestTask {

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_RUNNING = "running";
    public static final String STATUS_SUCCESS = "success";
    public static final String STATUS_FAILED = "failed";

    private Long taskId;
    private Long documentId;
    private String status;
    private Integer totalStages;
    private Integer currentStage;
    private String currentStageName;
    private Integer processedChunks;
    private Integer totalChunks;
    private LocalDateTime submitTime;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String errorMessage;
}
