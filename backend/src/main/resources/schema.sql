-- -- 创建数据库
-- CREATE DATABASE IF NOT EXISTS health_monitor DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
-- USE health_monitor;

-- 用户表
CREATE TABLE IF NOT EXISTS `user` (
    `id`          BIGINT AUTO_INCREMENT PRIMARY KEY,
    `username`    VARCHAR(50)  NOT NULL UNIQUE COMMENT '用户名',
    `password`    VARCHAR(255) NOT NULL COMMENT '加密密码',
    `nickname`    VARCHAR(50)  DEFAULT '' COMMENT '昵称',
    `age`         INT          DEFAULT NULL COMMENT '年龄',
    `gender`      TINYINT      DEFAULT 0 COMMENT '性别: 0未知 1男 2女',
    `avatar`      VARCHAR(255) DEFAULT '' COMMENT '头像URL',
    `deleted`     TINYINT      DEFAULT 0,
    `create_time` DATETIME     DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 健康记录表（实时数据）
CREATE TABLE IF NOT EXISTS `health_record` (
    `id`          BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id`     BIGINT       NOT NULL COMMENT '用户ID',
    `heart_rate`  INT          NOT NULL COMMENT '心率 BPM',
    `spo2`        DECIMAL(5,2) NOT NULL COMMENT '血氧饱和度 %',
    `temperature` DECIMAL(5,2) DEFAULT NULL COMMENT '体温 °C',
    `status`      VARCHAR(20)  NOT NULL DEFAULT 'normal' COMMENT '健康状态: normal/warning/danger',
    `record_time` DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
    `deleted`     TINYINT      DEFAULT 0,
    INDEX idx_user_time (`user_id`, `record_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='健康记录表';

-- 健康报告表
CREATE TABLE IF NOT EXISTS `health_report` (
    `id`              BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id`         BIGINT       NOT NULL,
    `avg_heart_rate`  DECIMAL(6,2) DEFAULT NULL COMMENT '平均心率',
    `avg_spo2`        DECIMAL(5,2) DEFAULT NULL COMMENT '平均血氧',
    `min_heart_rate`  INT          DEFAULT NULL,
    `max_heart_rate`  INT          DEFAULT NULL,
    `min_spo2`        DECIMAL(5,2) DEFAULT NULL,
    `max_spo2`        DECIMAL(5,2) DEFAULT NULL,
    `health_score`    INT          DEFAULT NULL COMMENT '综合健康评分 0-100',
    `health_level`    VARCHAR(20)  DEFAULT NULL COMMENT '健康等级: excellent/good/fair/poor',
    `report_content`  TEXT         DEFAULT NULL COMMENT '报告内容JSON',
    `suggestions`     TEXT         DEFAULT NULL COMMENT '健康建议',
    `report_date`     DATE         NOT NULL COMMENT '报告日期',
    `deleted`         TINYINT      DEFAULT 0,
    `create_time`     DATETIME     DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_date (`user_id`, `report_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='健康报告表';

-- 预警记录表
CREATE TABLE IF NOT EXISTS `alert_record` (
    `id`          BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id`     BIGINT      NOT NULL,
    `alert_type`  VARCHAR(30) NOT NULL COMMENT '预警类型: heart_rate_high/heart_rate_low/spo2_low',
    `alert_value` VARCHAR(50) NOT NULL COMMENT '预警值',
    `alert_msg`   VARCHAR(255) DEFAULT '' COMMENT '预警描述',
    `is_read`     TINYINT     DEFAULT 0 COMMENT '是否已读',
    `alert_time`  DATETIME    DEFAULT CURRENT_TIMESTAMP,
    `deleted`     TINYINT     DEFAULT 0,
    INDEX idx_user_read (`user_id`, `is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预警记录表';

-- 插入测试用户 (密码: 123456 的BCrypt)
INSERT INTO `user` (`username`, `password`, `nickname`, `age`, `gender`) VALUES
('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '管理员', 30, 1),
('test',  '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '测试用户', 25, 2);

-- 插入一周模拟数据（用户ID=1）
INSERT INTO `health_record` (`user_id`, `heart_rate`, `spo2`, `temperature`, `status`, `record_time`) VALUES
(1, 72, 98.5, 36.5, 'normal',  NOW() - INTERVAL 6 DAY),
(1, 78, 97.8, 36.6, 'normal',  NOW() - INTERVAL 5 DAY),
(1, 95, 96.2, 36.8, 'warning', NOW() - INTERVAL 4 DAY),
(1, 68, 98.9, 36.4, 'normal',  NOW() - INTERVAL 3 DAY),
(1, 105,94.5, 37.1, 'danger',  NOW() - INTERVAL 2 DAY),
(1, 74, 99.0, 36.5, 'normal',  NOW() - INTERVAL 1 DAY),
(1, 71, 98.7, 36.3, 'normal',  NOW());