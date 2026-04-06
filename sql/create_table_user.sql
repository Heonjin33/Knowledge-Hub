-- ----------------------------
-- 用户信息表
-- 存储用户基础信息、角色、VIP信息，支持逻辑删除
-- 引擎：InnoDB 字符集：utf8mb4（支持emoji） 排序规则：utf8mb4_unicode_ci
-- ----------------------------
USE hyeon_knowledge_hub;
CREATE TABLE `user` (
                        `id`              BIGINT UNSIGNED    NOT NULL AUTO_INCREMENT COMMENT '用户唯一标识（主键自增）',
                        `account`         VARCHAR(50)        NOT NULL COMMENT '用户账号（唯一）',
                        `password`        VARCHAR(100)       NOT NULL COMMENT '用户密码（加密存储）',
                        `nickname`        VARCHAR(50)        DEFAULT NULL COMMENT '用户昵称',
                        `phone`           CHAR(11)           NOT NULL COMMENT '手机号（11位，唯一）',
                        `email`           VARCHAR(100)       DEFAULT NULL COMMENT '邮箱（唯一）',
                        `avatar`          VARCHAR(255)       DEFAULT NULL COMMENT '用户头像URL',
                        `gender`          TINYINT UNSIGNED   DEFAULT '0' COMMENT '性别：0-未知 1-男 2-女',
                        `status`          TINYINT UNSIGNED   NOT NULL DEFAULT '1' COMMENT '账号状态：0-禁用 1-正常',
                        `role`            VARCHAR(10)        NOT NULL DEFAULT 'USER' COMMENT '用户角色',

                        `vip_open_time`   DATETIME           DEFAULT NULL COMMENT 'VIP开通时间（仅VIP用户有效）',
                        `vip_expire_time` DATETIME           DEFAULT NULL COMMENT 'VIP过期时间（仅VIP用户有效）',
                        `vip_level`       TINYINT UNSIGNED   DEFAULT NULL COMMENT 'VIP等级（仅VIP用户有效）',
                        `is_delete`       TINYINT UNSIGNED   NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
                        `create_time`     DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                        `update_time`     DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

                        PRIMARY KEY (`id`) COMMENT '主键索引',
                        UNIQUE KEY `uk_account` (`account`) COMMENT '账号唯一索引',
                        UNIQUE KEY `uk_phone` (`phone`) COMMENT '手机号唯一索引',
                        UNIQUE KEY `uk_email` (`email`) COMMENT '邮箱唯一索引',
                        KEY `idx_role` (`role`) COMMENT '角色普通索引',
                        KEY `idx_is_delete` (`is_delete`) COMMENT '逻辑删除索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户信息表';