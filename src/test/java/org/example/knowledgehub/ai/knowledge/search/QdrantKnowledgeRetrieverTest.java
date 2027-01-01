package org.example.knowledgehub.ai.knowledge.search;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import org.example.knowledgehub.ai.harness.capability.rag.RagSource;
import org.example.knowledgehub.ai.knowledge.RagConfig;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class QdrantKnowledgeRetrieverTest {

    /** 验证：抽离后的共同检索器沿用原有查询参数和片段字段映射。 */
    @Test
    void keepsTheExistingHttpSearchContract() {
        var embeddings = mock(EmbeddingModel.class);
        when(embeddings.embed("语法")).thenReturn(Response.from(Embedding.from(new float[]{0.25f, 0.5f})));
        var config = new RagConfig();
        config.getQdrant().setHost("qdrant.test");
        config.getQdrant().setCollectionName("course");
        var retriever = new QdrantKnowledgeRetriever(embeddings, config);
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        ReflectionTestUtils.setField(retriever, "http", builder.build());

        // 用 HTTP 替身验证只需 payload 和分数即可还原候选，载荷同时包含字符串和数值字段。
        server.expect(requestTo("http://qdrant.test:6333/collections/course/points/query"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"query":[0.25,0.5],"limit":5,"score_threshold":0.65,"with_payload":true,"with_vector":false}
                        """))
                .andRespond(withSuccess("""
                        {"result":{"points":[{"id":"point-id","score":0.87,"payload":{
                            "text_segment":"语法片段","documentId":"42","fileName":"资料.docx","chunkIndex":3}}]}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(retriever.retrieve("语法", 5, 0.65))
                .containsExactly(new RagSource("point-id", 3, 42L, "资料.docx", "语法片段", 0.87));
        server.verify();
    }
}
