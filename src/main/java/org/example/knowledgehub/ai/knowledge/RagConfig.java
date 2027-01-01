package org.example.knowledgehub.ai.knowledge;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.qdrant.QdrantEmbeddingStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "rag")
@Data
public class RagConfig {

    private QdrantProperties qdrant = new QdrantProperties();
    private EmbeddingProperties embedding = new EmbeddingProperties();
    private RetrieverProperties retriever = new RetrieverProperties();
    private ChunkerProperties chunker = new ChunkerProperties();
    private AnnotationProperties annotation = new AnnotationProperties();

    @Bean
    @ConditionalOnProperty(prefix = "rag.embedding", name = "api-key", matchIfMissing = false)
    public EmbeddingModel embeddingModel() {
        return OpenAiEmbeddingModel.builder()
                .baseUrl(embedding.getBaseUrl())
                .apiKey(embedding.getApiKey())
                .modelName(embedding.getModelName())
                .dimensions(embedding.getDimension())
                .build();
    }

    @Bean
    @ConditionalOnProperty(prefix = "rag.qdrant", name = "host", matchIfMissing = false)
    public EmbeddingStore<TextSegment> embeddingStore() {
        return QdrantEmbeddingStore.builder()
                .host(qdrant.getHost())
                .port(qdrant.getGrpcPort())
                .collectionName(qdrant.getCollectionName())
                .build();
    }

    @Bean
    @ConditionalOnBean({EmbeddingStore.class, EmbeddingModel.class})
    public ContentRetriever contentRetriever(
            EmbeddingStore<TextSegment> embeddingStore,
            EmbeddingModel embeddingModel
    ) {
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(retriever.getMaxResults())
                .minScore(retriever.getMinScore())
                .build();
    }

    @Data
    public static class QdrantProperties {

        private String host;

        private int grpcPort;

        private int restPort = 6333;

        private String collectionName;
    }

    @Data
    public static class EmbeddingProperties {

        private String baseUrl;

        private String apiKey;

        private String modelName;

        private Integer dimension;
    }

    @Data
    public static class RetrieverProperties {

        private int maxResults = 5;

        private double minScore = 0.65;
    }

    @Data
    public static class ChunkerProperties {

        private int minSize = 100;

        private int targetSize = 800;

        private int maxSize = 1500;

        private int subheadingBonus = 200;
    }

    @Data
    public static class AnnotationProperties {

        private int batchSize = 3;

        private int maxSummaryLength = 100;

        private int minKeywords = 3;
    }
}
