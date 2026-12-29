CREATE TABLE IF NOT EXISTS `community_post_comment` (
    `id`          BIGINT UNSIGNED  NOT NULL COMMENT '评论ID，应用生成雪花ID',
    `post_id`     BIGINT UNSIGNED  NOT NULL COMMENT '所属帖子ID，关联 community_post.id',
    `author_id`   BIGINT UNSIGNED  NOT NULL COMMENT '评论者用户ID，关联 user.id',
    `content`     VARCHAR(500)     NOT NULL COMMENT '评论正文，纯文本',
    `is_delete`   TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '0-正常，1-已删除',
    `deleted_by`  BIGINT UNSIGNED  DEFAULT NULL COMMENT '删除人用户ID',
    `delete_time` DATETIME         DEFAULT NULL COMMENT '删除时间',
    `create_time` DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评论发布时间',

    PRIMARY KEY (`id`),
    KEY `idx_comment_post_feed` (`post_id`, `is_delete`, `create_time`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='动态广场帖子评论表';

CREATE TABLE IF NOT EXISTS `community_post_like` (
    `post_id`     BIGINT UNSIGNED NOT NULL COMMENT '帖子ID，关联 community_post.id',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '点赞用户ID，关联 user.id',
    `create_time` DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',

    PRIMARY KEY (`post_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='动态广场帖子点赞表';

CREATE TABLE IF NOT EXISTS `community_post_view` (
    `post_id`   BIGINT UNSIGNED NOT NULL COMMENT '帖子ID，关联 community_post.id',
    `user_id`   BIGINT UNSIGNED NOT NULL COMMENT '阅览用户ID，关联 user.id',
    `view_date` DATE            NOT NULL COMMENT '服务端业务时区的阅览日期',

    PRIMARY KEY (`post_id`, `user_id`, `view_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='动态广场帖子阅览去重表';

ALTER TABLE `community_post`
    ADD COLUMN `comment_count` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '可见评论数',
    ADD COLUMN `like_count`    BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '有效点赞数',
    ADD COLUMN `view_count`    BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '累计有效阅览量';
