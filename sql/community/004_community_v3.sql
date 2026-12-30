-- 动态广场 V3 迁移。请在已执行 001、002、003 的目标库中执行一次。
-- 需求 1：Markdown 长文章、摘要及正文图片。
ALTER TABLE `community_post`
    MODIFY COLUMN `content`        MEDIUMTEXT   NOT NULL COMMENT '帖子正文，按 content_format 保存纯文本或 Markdown 源文',
    ADD COLUMN    `content_format` VARCHAR(16)  NOT NULL DEFAULT 'PLAIN' COMMENT '正文格式：PLAIN 或 MARKDOWN',
    ADD COLUMN    `title`          VARCHAR(100) DEFAULT NULL COMMENT '文章标题，短动态为空',
    ADD COLUMN    `summary`        VARCHAR(200) NOT NULL DEFAULT '' COMMENT '广场列表展示用纯文本摘要';

CREATE TABLE `community_post_image` (
    `id`           BIGINT UNSIGNED NOT NULL COMMENT '图片ID，应用生成雪花ID',
    `owner_id`     BIGINT UNSIGNED NOT NULL COMMENT '上传者用户ID，关联 user.id',
    `post_id`      BIGINT UNSIGNED DEFAULT NULL COMMENT '所属帖子ID，待引用时为空',
    `object_key`   VARCHAR(255)    NOT NULL COMMENT 'COS 对象键',
    `media_type`   VARCHAR(32)     NOT NULL COMMENT '校验后的图片媒体类型',
    `size_bytes`   BIGINT UNSIGNED NOT NULL COMMENT '图片字节数',
    `status`       VARCHAR(16)     NOT NULL COMMENT 'UPLOADING、PENDING、ATTACHED、RETIRED 或 DELETING',
    `expire_time`  DATETIME        DEFAULT NULL COMMENT '可进入清理流程的最早时间，有效引用期间为空',
    `create_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
    `update_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP
                                   ON UPDATE CURRENT_TIMESTAMP COMMENT '记录更新时间',

    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_post_image_object_key` (`object_key`),
    KEY `idx_post_image_post_status` (`post_id`, `status`),
    KEY `idx_post_image_cleanup` (`status`, `expire_time`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='动态广场正文图片表';

-- 需求 4：评论点赞计数、最热排序索引及账号点赞关系。
ALTER TABLE `community_post_comment`
    ADD COLUMN `like_count` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '评论有效点赞数',
    ADD KEY `idx_comment_post_hot` (`post_id`, `is_delete`, `like_count` DESC, `create_time` ASC, `id` ASC);

CREATE TABLE `community_post_comment_like` (
    `comment_id`  BIGINT UNSIGNED NOT NULL COMMENT '评论ID，关联 community_post_comment.id',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '点赞用户ID，关联 user.id',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',

    PRIMARY KEY (`comment_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='动态广场评论点赞表';

-- 按字符而非字节截取纯文本摘要，保留帖子的原有编辑时间。
UPDATE `community_post`
SET `summary` = LEFT(`content`, 200),
    `update_time` = `update_time`
WHERE `id` > 0
  AND `content_format` = 'PLAIN'
  AND `summary` = '';
