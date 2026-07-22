-- ========================================
-- AI面试题生成平台 - 数据库初始化脚本
-- 使用方式：mysql -u root -p < schema.sql
-- ========================================

CREATE DATABASE IF NOT EXISTS interview_db
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE interview_db;

-- 用户表
CREATE TABLE IF NOT EXISTS `user` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    `username`      VARCHAR(50)  NOT NULL                  COMMENT '用户名，唯一',
    `password`      VARCHAR(255) NOT NULL                  COMMENT '密码(bcrypt加密)',
    `nickname`      VARCHAR(50)  DEFAULT NULL              COMMENT '昵称',
    `avatar`        VARCHAR(255) DEFAULT NULL              COMMENT '头像URL',
    `email`         VARCHAR(100) DEFAULT NULL              COMMENT '邮箱',
    `status`        TINYINT      DEFAULT 1                 COMMENT '状态：0-禁用 1-正常',
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `is_deleted`    TINYINT      DEFAULT 0                 COMMENT '逻辑删除：0-未删 1-已删',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- 面试试题表
CREATE TABLE IF NOT EXISTS `question` (
    `id`                BIGINT       NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    `user_id`           BIGINT       NOT NULL                  COMMENT '所属用户ID',
    `job_title`         VARCHAR(100) NOT NULL                  COMMENT '岗位名称，如"Java后端"',
    `years_of_exp`      VARCHAR(20)  NOT NULL                  COMMENT '工作年限，如"3-5年"',
    `difficulty`        VARCHAR(10)  NOT NULL                  COMMENT '难度：easy/medium/hard',
    `question_type`     VARCHAR(20)  NOT NULL                  COMMENT '题型：multiple-choice/short-answer/coding/scenario',
    `title`             VARCHAR(500) NOT NULL                  COMMENT '题目标题/题干',
    `content`           TEXT         NOT NULL                  COMMENT '题目完整内容(含选项、代码等)',
    `answer`            TEXT         DEFAULT NULL              COMMENT '参考答案/解析',
    `tags`              VARCHAR(255) DEFAULT NULL              COMMENT '标签，逗号分隔',
    `coze_conversation_id` VARCHAR(100) DEFAULT NULL           COMMENT '扣子对话ID',
    `generate_params`   VARCHAR(1000) DEFAULT NULL             COMMENT '生成时的原始参数JSON',
    `status`            TINYINT      DEFAULT 1                 COMMENT '状态：0-草稿 1-正常 2-已删除',
    `create_time`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `is_deleted`        TINYINT      DEFAULT 0                 COMMENT '逻辑删除：0-未删 1-已删',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_job_title` (`job_title`),
    KEY `idx_difficulty` (`difficulty`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='面试试题表';

-- 试题收藏表
CREATE TABLE IF NOT EXISTS `favorite` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT  COMMENT '主键ID',
    `user_id`       BIGINT       NOT NULL                  COMMENT '用户ID',
    `question_id`   BIGINT       NOT NULL                  COMMENT '试题ID',
    `remark`        VARCHAR(200) DEFAULT NULL              COMMENT '收藏备注/标签',
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
    `is_deleted`    TINYINT      DEFAULT 0                 COMMENT '逻辑删除：0-未删 1-已删',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_question` (`user_id`, `question_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_question_id` (`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='试题收藏表';

-- 插入测试用户（密码需通过后端 BCrypt 加密后替换）
INSERT INTO `user` (`id`, `username`, `password`, `nickname`, `status`)
VALUES (1, 'admin', '请使用BCrypt加密后的密码替换', '管理员', 1)
ON DUPLICATE KEY UPDATE `nickname` = VALUES(`nickname`);
