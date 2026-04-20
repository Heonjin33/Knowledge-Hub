USE knowledge_hub;

-- ----------------------------
-- 邮箱验证码表
-- 存储用户注册、登录等场景下的邮箱验证码记录
-- ----------------------------
CREATE TABLE `email_verification` (
    `id`             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `email`          VARCHAR(100)    NOT NULL COMMENT '目标邮箱',
    `code`           VARCHAR(10)     NOT NULL COMMENT '验证码（6位数字）',
    `type`           VARCHAR(20)     NOT NULL COMMENT '验证码类型：register-注册 login-登录 bind-绑定邮箱',
    `status`         TINYINT UNSIGNED NOT NULL DEFAULT '0' COMMENT '状态：0-未使用 1-已使用 2-已过期',
    `user_id`        BIGINT UNSIGNED DEFAULT NULL COMMENT '关联用户ID（登录场景需要）',
    `expire_time`    DATETIME        NOT NULL COMMENT '过期时间',
    `create_time`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `is_delete`      TINYINT UNSIGNED NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_email` (`email`),
    KEY `idx_email_type_status` (`email`, `type`, `status`),
    KEY `idx_expire_time` (`expire_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='邮箱验证码表';
