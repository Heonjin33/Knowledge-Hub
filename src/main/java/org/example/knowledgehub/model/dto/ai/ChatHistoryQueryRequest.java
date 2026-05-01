package org.example.knowledgehub.model.dto.ai;

import lombok.Data;
import org.example.knowledgehub.common.PageRequest;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class ChatHistoryQueryRequest extends PageRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 消息ID
     */
    private Long id;

    /**
     * 会话ID
     */
    private Long conversationId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 消息角色 User or AI
     */
    private String role;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 游标查询-最后一条记录创建时间
     * 用于分页查询，获取早于此时间的消息
     */
    private LocalDateTime createTime;
}
