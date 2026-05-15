package org.example.knowledgehub.model.vo.rag;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * RAG 知识文档入库任务状态 VO。
 */
@Data
public class RagIngestTaskVO {

    private Long documentId;
    private String status;
    private Integer currentStage;
    private Integer totalStages;
    private String currentStageName;
    private Integer processedChunks;
    private Integer totalChunks;
    private LocalDateTime submitTime;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String errorMessage;
    private Integer progressPercent;
}
