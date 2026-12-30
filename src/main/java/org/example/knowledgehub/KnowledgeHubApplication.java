package org.example.knowledgehub;

import dev.langchain4j.community.store.embedding.redis.spring.RedisEmbeddingStoreAutoConfiguration;
import dev.langchain4j.openai.spring.AutoConfig;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

@EnableAspectJAutoProxy(exposeProxy = true)
@EnableScheduling
@SpringBootApplication(exclude = {RedisEmbeddingStoreAutoConfiguration.class, AutoConfig.class})
@MapperScan("org.example.knowledgehub.mapper")

public class KnowledgeHubApplication {
    
    public static void main(String[] args) {
        System.setProperty(
            "langchain4j.http.clientBuilderFactory",
            "dev.langchain4j.http.client.spring.restclient.SpringRestClientBuilderFactory"
        );
        SpringApplication.run(KnowledgeHubApplication.class, args);
    }

}
