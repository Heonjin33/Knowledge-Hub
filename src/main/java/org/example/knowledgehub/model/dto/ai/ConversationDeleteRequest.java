package org.example.knowledgehub.model.dto.ai;

import lombok.Data;

import java.io.Serializable;

@Data
public class ConversationDeleteRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 会话ID
     */
    private Long conversationId;
}
