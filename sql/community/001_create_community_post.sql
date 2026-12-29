CREATE TABLE `community_post` (
    `id`          BIGINT UNSIGNED  NOT NULL COMMENT '帖子ID，应用生成雪花ID',
    `author_id`   BIGINT UNSIGNED  NOT NULL COMMENT '作者用户ID，关联 user.id',
    `content`     VARCHAR(1000)    NOT NULL COMMENT '帖子正文，纯文本',
    `is_delete`   TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '0-正常，1-已删除',
    `deleted_by`  BIGINT UNSIGNED  DEFAULT NULL COMMENT '删除人用户ID',
    `delete_time` DATETIME         DEFAULT NULL COMMENT '删除时间',
    `create_time` DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建及发布时间',
    `update_time` DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP
                                   ON UPDATE CURRENT_TIMESTAMP COMMENT '记录更新时间',

    PRIMARY KEY (`id`),
    KEY `idx_post_feed` (`is_delete`, `create_time`, `id`),
    KEY `idx_post_author_feed` (`author_id`, `is_delete`, `create_time`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='动态广场帖子表';