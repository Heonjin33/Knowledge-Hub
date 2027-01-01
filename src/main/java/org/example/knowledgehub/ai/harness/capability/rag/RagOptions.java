package org.example.knowledgehub.ai.harness.capability.rag;

import java.util.function.BiFunction;

public record RagOptions(KnowledgeRetriever retriever, int maxResults, double minScore,
                         BiFunction<String, String, String> renderInput, String noResultsContext) {}
