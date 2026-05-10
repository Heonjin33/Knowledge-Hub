package org.example.knowledgehub.ai;

import jakarta.annotation.Resource;
import org.example.knowledgehub.ai.AiChatGenerator.AiChatGeneratorFacade;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import reactor.core.publisher.Flux;

import java.util.List;


@SpringBootTest
class AiChatGeneratorFacadeTest {

    @Resource
    private AiChatGeneratorFacade aiChatGeneratorFacade;
    @Test
    void chatGeneratorTest(){
        aiChatGeneratorFacade.generateChat("讲解这句话：While we may enjoy the moment, we are rarely conscious " +
                "of the deeper forces and hidden constraints that shape our daily choices and govern the way we live.",
                1L, 1L);
    }

    @Test
    void streamTest(){
        Flux<String> chatStream = aiChatGeneratorFacade.generateChat("讲解这句话：While we may enjoy the moment, we are rarely conscious " +
                "of the deeper forces and hidden constraints that shape our daily choices and govern the way we live.",
                1L, 1L);
        List<String> result = chatStream.collectList().block();

        Assertions.assertNotNull(result);

        String completeResult = String.join("", result);
        Assertions.assertNotNull(completeResult);

    }


}