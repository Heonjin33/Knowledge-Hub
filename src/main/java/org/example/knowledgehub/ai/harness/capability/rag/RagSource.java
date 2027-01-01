package org.example.knowledgehub.ai.harness.capability.rag;

public record RagSource(String embeddingId, Integer chunkIndex, Long documentId,
                        String documentTitle, String content, Double score) {}
