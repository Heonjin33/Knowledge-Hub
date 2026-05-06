-- ----------------------------
-- 班级表与班级成员表
-- 支持老师创建班级，学生通过班级码 + 加入密码加入班级
-- 引擎：InnoDB 字符集：utf8mb4 排序规则：utf8mb4_unicode_ci
-- 主键ID：使用雪花算法（ASSIGN_ID），非自增
-- ----------------------------
USE knowledge_hub;

CREATE TABLE `classroom` (
    `id`                 BIGINT UNSIGNED    NOT NULL COMMENT '班级唯一标识（雪花算法主键）',
    `name`               VARCHAR(100)       NOT NULL COMMENT '班级名称',
    `code`               VARCHAR(20)        NOT NULL COMMENT '班级码（唯一，用于学生加入）',
    `join_password_hash` VARCHAR(100)       NOT NULL COMMENT '班级加入密码哈希值',
    `join_password`      VARCHAR(20)        DEFAULT NULL COMMENT '当前班级加入密码明文，仅教师可查看',
    `teacher_id`         BIGINT UNSIGNED    NOT NULL COMMENT '创建班级的老师用户ID',

    `description`        VARCHAR(500)       DEFAULT NULL COMMENT '班级简介',
    `cover_url`          VARCHAR(255)       DEFAULT NULL COMMENT '班级封面图URL',

    `student_count`      INT UNSIGNED       NOT NULL DEFAULT 0 COMMENT '当前学生数量',
    `max_student_count`  INT UNSIGNED       DEFAULT NULL COMMENT '班级人数上限，NULL表示不限制',

    `join_enabled`       TINYINT UNSIGNED   NOT NULL DEFAULT '1' COMMENT '是否允许加入：0-不允许 1-允许',
    `join_expire_time`   DATETIME           DEFAULT NULL COMMENT '加入截止时间，NULL表示长期有效',

    `status`             TINYINT UNSIGNED   NOT NULL DEFAULT '1' COMMENT '班级状态：0-停用 1-正常',
    `is_delete`          TINYINT UNSIGNED   NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
    `create_time`        DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`        DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_code` (`code`),
    KEY `idx_teacher_id` (`teacher_id`),
    KEY `idx_status_delete` (`status`, `is_delete`),
    KEY `idx_join_enabled` (`join_enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='班级信息表';

CREATE TABLE `class_member` (
                                `id`           BIGINT UNSIGNED    NOT NULL COMMENT '班级成员记录唯一标识（雪花算法主键）',
                                `class_id`     BIGINT UNSIGNED    NOT NULL COMMENT '班级ID',
                                `user_id`      BIGINT UNSIGNED    NOT NULL COMMENT '用户ID',

                                `member_role`  TINYINT UNSIGNED   NOT NULL DEFAULT '0' COMMENT '班级内角色：0-学生 1-老师 2-助教',
                                `status`       TINYINT UNSIGNED   NOT NULL DEFAULT '1' COMMENT '成员状态：0-已退出 1-正常 2-被移出 3-待审核',

                                `join_time`    DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
                                `leave_time`   DATETIME           DEFAULT NULL COMMENT '退出或被移出时间',
                                `operator_id`  BIGINT UNSIGNED    DEFAULT NULL COMMENT '操作人ID，如移出学生的老师ID',
                                `remark`       VARCHAR(255)       DEFAULT NULL COMMENT '成员备注，如老师给学生设置的备注',

                                `is_delete`    TINYINT UNSIGNED   NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
                                `create_time`  DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                `update_time`  DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

                                PRIMARY KEY (`id`),
                                UNIQUE KEY `uk_class_user` (`class_id`, `user_id`),
                                KEY `idx_class_role_status` (`class_id`, `member_role`, `status`, `is_delete`),
                                KEY `idx_user_status` (`user_id`, `status`, `is_delete`),
                                KEY `idx_operator_id` (`operator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='班级成员关系表';
