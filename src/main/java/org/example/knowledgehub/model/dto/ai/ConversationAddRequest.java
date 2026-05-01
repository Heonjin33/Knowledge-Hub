package org.example.knowledgehub.model.dto.ai;

import lombok.Data;

import java.io.Serializable;

/**
 * AI 对话请求 DTO
 */
@Data
public class ConversationAddRequest implements Serializable {

    private static final long serialVersionUID = 1L;
    /**
     * 初始化提示词
     */
    private String initPrompt;


}
