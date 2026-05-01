package org.example.knowledgehub.model.dto.ai;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户发起聊天请求
 */
@Data
public class ChatRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 会话ID
     */
    private Long conversationId;

    /**
     * 用户消息
     */
    private String userMessage;
}
