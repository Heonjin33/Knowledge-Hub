-- 会话表（记录用户与AI会话）
CREATE TABLE chat_conversation (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '会话ID',
    user_id         BIGINT NOT NULL COMMENT '所属用户ID',
    title           VARCHAR(255) DEFAULT '新对话' COMMENT '会话标题（可AI生成摘要）',
    model           VARCHAR(64) DEFAULT 'deepseek-chat' COMMENT '使用的模型名称',
    status          TINYINT DEFAULT 1 COMMENT '状态：0-删除 1-正常',
    token_usage     BIGINT DEFAULT 0 COMMENT '累计消耗token数',
    message_count   INT DEFAULT 0 COMMENT '累计消息数',
    init_prompt     TEXT NOT NULL COMMENT '创建会话时初始提示词',
    create_time     DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '会话创建时间' ,
    update_time     DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '会话更新时间',
    is_delete       TINYINT DEFAULT 0 COMMENT '是否删除',
    INDEX idx_user_id (user_id),
    INDEX idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI会话记录表';

-- 具体对话表（一个会话包含多轮对话）
CREATE TABLE chat_message (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '消息ID',
    conversation_id BIGINT NOT NULL COMMENT '所属会话ID',
    role            VARCHAR(16) NOT NULL COMMENT '角色：user / assistant',
    content         TEXT NOT NULL COMMENT '消息内容',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    reference_docs  JSON COMMENT 'RAG引用文档列表（JSON数组）',
    token_count     INT DEFAULT 0 COMMENT '本条消息token数',
    latency_ms      INT DEFAULT 0 COMMENT '响应耗时（毫秒）',
    create_time     DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_delete       TINYINT DEFAULT 0,
    INDEX idx_conversation_id (conversation_id),
    INDEX idx_create_time (create_time),
    INDEX idx_conversationID_createTime (conversation_id, create_time) -- 游标查询聊天记录
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI消息记录表';