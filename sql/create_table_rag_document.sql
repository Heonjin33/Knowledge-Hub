CREATE TABLE IF NOT EXISTS rag_document
(
    id            BIGINT                              NOT NULL COMMENT '主键'
        PRIMARY KEY,
    file_name     VARCHAR(255)                        NOT NULL COMMENT '服务端保存文件名',
    original_name VARCHAR(255)                        NOT NULL COMMENT '原始文件名',
    file_path     VARCHAR(512)                        NOT NULL COMMENT '本地文件路径',
    file_type     VARCHAR(32)                         NOT NULL COMMENT '文件类型',
    file_size     BIGINT                              NOT NULL COMMENT '文件大小，单位字节',
    status        TINYINT   DEFAULT 0                 NOT NULL COMMENT '入库状态：0-已上传，1-已入库，2-入库失败，3-入库中',
    segment_count INT       DEFAULT 0                 NOT NULL COMMENT '文档切片数量',
    vector_count  INT       DEFAULT 0                 NOT NULL COMMENT '写入向量数量',
    error_message VARCHAR(1000)                       NULL COMMENT '入库失败信息',
    created_by    BIGINT                              NOT NULL COMMENT '上传管理员ID',
    create_time   DATETIME  DEFAULT CURRENT_TIMESTAMP NOT NULL COMMENT '创建时间',
    update_time   DATETIME  DEFAULT CURRENT_TIMESTAMP NOT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_delete     TINYINT   DEFAULT 0                 NOT NULL COMMENT '是否删除：0-未删除，1-已删除',
    INDEX idx_rag_document_create_time (create_time)
)
    COMMENT 'RAG知识文档表';
