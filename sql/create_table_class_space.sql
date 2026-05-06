-- ----------------------------
-- 班级空间扩展表
-- 支持班级共享文件、班级公告阅读状态和班级日历事件
-- ----------------------------
USE knowledge_hub;

CREATE TABLE `class_shared_file` (
    `id`            BIGINT UNSIGNED  NOT NULL COMMENT '共享文件唯一标识（雪花算法主键）',
    `class_id`      BIGINT UNSIGNED  NOT NULL COMMENT '班级ID',
    `uploader_id`   BIGINT UNSIGNED  NOT NULL COMMENT '上传教师用户ID',
    `file_name`     VARCHAR(255)     NOT NULL COMMENT '服务端保存文件名',
    `original_name` VARCHAR(255)     NOT NULL COMMENT '用户上传时的原始文件名',
    `file_path`     VARCHAR(500)     NOT NULL COMMENT '服务端本地保存路径',
    `content_type`  VARCHAR(120)              DEFAULT NULL COMMENT '文件MIME类型',
    `file_size`     BIGINT UNSIGNED  NOT NULL COMMENT '文件大小，单位字节',
    `description`   VARCHAR(500)              DEFAULT NULL COMMENT '文件说明',
    `is_delete`     TINYINT UNSIGNED NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
    `create_time`   DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`   DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_class_time` (`class_id`, `create_time`),
    KEY `idx_uploader_id` (`uploader_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='班级共享文件表';

CREATE TABLE `class_announcement` (
    `id`           BIGINT UNSIGNED  NOT NULL COMMENT '公告唯一标识（雪花算法主键）',
    `class_id`     BIGINT UNSIGNED  NOT NULL COMMENT '班级ID',
    `publisher_id` BIGINT UNSIGNED  NOT NULL COMMENT '发布人用户ID',
    `title`        VARCHAR(100)     NOT NULL COMMENT '公告标题',
    `content`      TEXT             NOT NULL COMMENT '公告内容',
    `pinned`       TINYINT UNSIGNED NOT NULL DEFAULT '0' COMMENT '是否置顶：0-否 1-是',
    `publish_time` DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
    `status`       TINYINT UNSIGNED NOT NULL DEFAULT '1' COMMENT '公告状态：0-已撤回 1-已发布',
    `is_delete`    TINYINT UNSIGNED NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
    `create_time`  DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_class_publish` (`class_id`, `pinned`, `publish_time`),
    KEY `idx_publisher_id` (`publisher_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='班级公告表';

CREATE TABLE `class_announcement_read` (
    `id`              BIGINT UNSIGNED  NOT NULL COMMENT '阅读记录唯一标识（雪花算法主键）',
    `announcement_id` BIGINT UNSIGNED  NOT NULL COMMENT '公告ID',
    `class_id`        BIGINT UNSIGNED  NOT NULL COMMENT '班级ID',
    `user_id`         BIGINT UNSIGNED  NOT NULL COMMENT '已读用户ID',
    `read_time`       DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次阅读时间',
    `is_delete`       TINYINT UNSIGNED NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
    `create_time`     DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_announcement_user` (`announcement_id`, `user_id`),
    KEY `idx_class_user` (`class_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='班级公告阅读记录表';

CREATE TABLE `class_calendar_event` (
    `id`          BIGINT UNSIGNED  NOT NULL COMMENT '日历事件唯一标识（雪花算法主键）',
    `class_id`    BIGINT UNSIGNED  NOT NULL COMMENT '班级ID',
    `creator_id`  BIGINT UNSIGNED  NOT NULL COMMENT '创建事件的教师用户ID',
    `title`       VARCHAR(100)     NOT NULL COMMENT '事件标题',
    `content`     VARCHAR(1000)             DEFAULT NULL COMMENT '事件说明',
    `event_type`  VARCHAR(40)      NOT NULL DEFAULT 'other' COMMENT '事件类型：exam/course/homework/other等',
    `start_time`  DATETIME         NOT NULL COMMENT '事件开始时间',
    `end_time`    DATETIME                  DEFAULT NULL COMMENT '事件结束时间',
    `related_id`  BIGINT UNSIGNED           DEFAULT NULL COMMENT '关联业务ID，预留给考试等模块',
    `is_delete`   TINYINT UNSIGNED NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
    `create_time` DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_class_start` (`class_id`, `start_time`),
    KEY `idx_creator_id` (`creator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='班级日历事件表';
