package org.example.knowledgehub.ai;


import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.ai.utils.TokenCounterListener;
import org.example.knowledgehub.model.entity.TitleResult;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

@Service
@Slf4j
public class AiChatGeneratorFacade {

    @Resource
    private AiChatGeneratorServiceFactory aiChatGeneratorServiceFactory;

    @Resource
    private TokenCounterListener tokenCounterListener;

    /**
     * 流式输出回答用户提问
     * @param userMessage 用户提示词
     * @return 返回流式输出结果
     */
    public Flux<String> generateChat(String userMessage){
        AiChatGeneratorService aiChatGeneratorService = aiChatGeneratorServiceFactory.getAiChatGeneratorService();
        Flux<String> result = aiChatGeneratorService.generateChatMessage(userMessage);

        // 收集流式输出的token
        StringBuilder contentBuilder = new StringBuilder();
        return result
                .doOnNext(chunk ->{
                    //实时收集吐出的token
                    contentBuilder.append(chunk);
                });
    }

    /**
     * 返回会话标题
     * @param userMessage 用户初始提示词
     * @return 标题
     */
    public TitleResult getConversationTitle(String userMessage){
        AiChatGeneratorService conversationTitle = aiChatGeneratorServiceFactory.getConversationTitle();
        TitleResult result = new TitleResult();
        // AI 返回会话标题
        result.setTitle(conversationTitle.generateConversationTitle(userMessage));

        // 统计设置标题使用token数量
        Long inputTokens = tokenCounterListener.getTotalInputTokens();;
        Long outputTokens = tokenCounterListener.getTotalOutputTokens();
        result.setTokenUsage(inputTokens + outputTokens);

        return result;
    }

}
