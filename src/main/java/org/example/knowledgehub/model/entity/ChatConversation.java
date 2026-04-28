package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.util.Date;
import lombok.Data;

/**
 * AI会话记录表
 * @TableName chat_conversation
 */
@TableName(value ="chat_conversation")
@Data
public class ChatConversation {
    /**
     * 会话ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 所属用户ID
     */
    private Long userId;

    /**
     * 会话标题（可AI生成摘要）
     */
    private String title;

    /**
     * 使用的模型名称
     */
    private String model;

    /**
     * 状态：0-删除 1-正常
     */
    private Integer status;

    /**
     * 累计消耗token数
     */
    private Long tokenUsage;

    /**
     * 累计消息数
     */
    private Integer messageCount;

    /**
     * 会话创建时间
     */
    private Date createTime;

    /**
     * 会话更新时间
     */
    private Date updateTime;

    /**
     * 是否删除
     */
    private Integer isDelete;

    /**
     * 创建会话时初始提示词
     */
    private String initPrompt;
}