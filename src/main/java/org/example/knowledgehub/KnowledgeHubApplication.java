package org.example.knowledgehub;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

@EnableAspectJAutoProxy(exposeProxy = true)
@SpringBootApplication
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
