package org.example.knowledgehub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import jakarta.annotation.Resource;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.dto.ai.ConversationAddRequest;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.service.ChatConversationService;
import org.example.knowledgehub.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import reactor.core.publisher.Flux;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ChatConversationServiceImplTest {

    @Resource
    private ChatConversationService chatConversationService;

    @Resource
    private UserService userService;

    @Test
    void testChatWithAi() {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("id", 2046918071884455937L);
        User loginUser = userService.getOne(queryWrapper);
        ThrowUtils.throwIf(loginUser == null, ErrorCode.PARAMS_ERROR, "用户不存在");
        // 先创建会话
        ConversationAddRequest chatRequest = new ConversationAddRequest();
        chatRequest.setInitPrompt("请给我一些考研英语规划");
        Long conversationId = chatConversationService.createConversation(chatRequest.getInitPrompt(), loginUser);
        // 与AI对话，收集流式输出
        Flux<String> chat = chatConversationService.chatWithAi(conversationId, "请给我一些考研英语规划", loginUser);
        String result = chat.collectList().block().stream().reduce("", String::concat);
        // 断言AI返回了内容
        assertNotNull(result);
        assertFalse(result.isEmpty());
        System.out.println("AI回答: " + result);
    }
}