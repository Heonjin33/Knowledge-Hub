package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI消息记录表
 */
@Builder
@TableName(value ="chat_message")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessage {
    /**
     * 消息ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属会话ID
     */
    private Long conversationId;

    /**
     * 角色：user / assistant
     */
    private String role;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 消息内容
     */
    private String content;

    /**
     * RAG引用文档列表（JSON数组）
     */
    private Object referenceDocs;

    /**
     * 本条消息token数
     */
    private Integer tokenCount;

    /**
     * 响应耗时（毫秒）
     */
    private Integer latencyMs;

    /**
     * 
     */
    private Date createTime;

    /**
     * 
     */
    private Integer isDelete;
}