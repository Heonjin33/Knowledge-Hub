package org.example.knowledgehub.service;

import org.example.knowledgehub.model.entity.ChatConversation;
import com.baomidou.mybatisplus.extension.service.IService;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.model.dto.ai.ChatRequest;

/**
* @author 12494
* @description 针对表【chat_conversation(AI会话记录表)】的数据库操作Service
* @createDate 2026-04-27 19:42:09
*/
public interface ChatConversationService extends IService<ChatConversation> {

    /**
     * 创建会话
     * @param chatRequest 聊天dto
     * @param request 请求
     * @return 返回会话id
     */
    Long createConversation(ChatRequest chatRequest, HttpServletRequest request);
}
