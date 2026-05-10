package org.example.knowledgehub.ai;

import jakarta.annotation.Resource;
import org.example.knowledgehub.ai.AiChatGenerator.AiChatGeneratorService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import reactor.core.publisher.Flux;


@SpringBootTest
class AiChatGeneratorServiceTest {

    @Resource(name = "getAiChatGeneratorService")
    private AiChatGeneratorService aiChatGeneratorService;
    @Test
    void testMemory(){
        Flux<String> stringFlux = aiChatGeneratorService.generateChatMessage("给我一些备考建议", 1L);
        String result = stringFlux.collectList().block().stream().reduce("", String::concat);
        Assertions.assertNotNull(result);
        Flux<String> stringFlux2 = aiChatGeneratorService.generateChatMessage("我刚刚说什么了？", 1L);
        String result2 = stringFlux2.collectList().block().stream().reduce("", String::concat);
        Assertions.assertNotNull(result2);
    }


}