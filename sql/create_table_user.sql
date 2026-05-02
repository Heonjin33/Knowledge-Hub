-- ----------------------------
-- 用户信息表
-- 存储用户基础信息、角色、VIP信息，支持逻辑删除
-- 引擎：InnoDB 字符集：utf8mb4（支持emoji） 排序规则：utf8mb4_unicode_ci
-- 主键ID：使用雪花算法（ASSIGN_ID），非自增
-- ----------------------------
USE knowledge_hub;

CREATE TABLE `user` (
                        `id`              BIGINT UNSIGNED    NOT NULL COMMENT '用户唯一标识（雪花算法主键）',
                        `account`         VARCHAR(50)        NOT NULL COMMENT '用户账号（唯一）',
                        `password`        VARCHAR(100)       NOT NULL COMMENT '用户密码（加密存储）',
                        `nickname`        VARCHAR(50)        DEFAULT NULL COMMENT '用户昵称',
                        `phone`           CHAR(11)           DEFAULT NULL COMMENT '手机号（11位，唯一）',
                        `email`           VARCHAR(100)       DEFAULT NULL COMMENT '邮箱（唯一）',
                        `email_verified`  TINYINT UNSIGNED   NOT NULL DEFAULT '0' COMMENT '邮箱是否已验证：0-未验证 1-已验证',
                        `avatar`          VARCHAR(255)       DEFAULT NULL COMMENT '用户头像URL',
                        `gender`          TINYINT UNSIGNED   NOT NULL DEFAULT '0' COMMENT '性别：0-未知 1-男 2-女',
                        `status`          TINYINT UNSIGNED   NOT NULL DEFAULT '1' COMMENT '账号状态：0-禁用 1-正常',
                        `role`            VARCHAR(10)        NOT NULL DEFAULT 'USER' COMMENT '用户角色：USER-普通用户 VIP-VIP用户 ADMIN-管理员',
                        `vip_open_time`   DATETIME           DEFAULT NULL COMMENT 'VIP开通时间（仅VIP用户有效）',
                        `vip_expire_time` DATETIME           DEFAULT NULL COMMENT 'VIP过期时间（仅VIP用户有效）',
                        `vip_level`       TINYINT UNSIGNED   DEFAULT NULL COMMENT 'VIP等级（仅VIP用户有效）',

                        `article_count`   INT UNSIGNED       NOT NULL DEFAULT 0 COMMENT '文章数',
                        `follow_count`    INT UNSIGNED       NOT NULL DEFAULT 0 COMMENT '关注数',
                        `fans_count`      INT UNSIGNED       NOT NULL DEFAULT 0 COMMENT '粉丝数',
                        `like_count`      INT UNSIGNED       NOT NULL DEFAULT 0 COMMENT '获赞数',

                        `is_delete`       TINYINT UNSIGNED   NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
                        `create_time`     DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                        `update_time`     DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

                        PRIMARY KEY (`id`),
                        UNIQUE KEY `uk_account` (`account`),
                        UNIQUE KEY `uk_phone` (`phone`),
                        UNIQUE KEY `uk_email` (`email`),
                        KEY `idx_role` (`role`),
                        KEY `idx_is_delete` (`is_delete`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户信息表';
