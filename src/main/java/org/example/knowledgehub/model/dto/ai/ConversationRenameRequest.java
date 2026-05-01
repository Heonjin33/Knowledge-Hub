package org.example.knowledgehub.model.dto.ai;

import lombok.Data;

import java.io.Serializable;

@Data
public class ConversationRenameRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 会话ID
     */
    private Long conversationId;

    /**
     * 会话标题
     */
    private String title;
}
