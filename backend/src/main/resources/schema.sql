CREATE DATABASE IF NOT EXISTS consumption_analyzer 
DEFAULT CHARACTER SET utf8mb4 
DEFAULT COLLATE utf8mb4_unicode_ci;

USE consumption_analyzer;

CREATE TABLE IF NOT EXISTS `user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `open_id` VARCHAR(255) NOT NULL UNIQUE,
  `nick_name` VARCHAR(100) DEFAULT NULL,
  `avatar_url` VARCHAR(500) DEFAULT NULL,
  `gender` INT DEFAULT 0,
  `phone` VARCHAR(20) DEFAULT NULL,
  `preferences` TEXT DEFAULT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK_open_id` (`open_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS `consumption_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `amount` DECIMAL(10, 2) NOT NULL,
  `category` VARCHAR(50) NOT NULL,
  `is_planned` TINYINT(1) NOT NULL,
  `mood` VARCHAR(20) NOT NULL,
  `description` VARCHAR(500) DEFAULT NULL,
  `consumption_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `is_impulsive` TINYINT(1) DEFAULT NULL,
  `prediction_result` VARCHAR(20) DEFAULT NULL,
  `prediction_confidence` DECIMAL(5, 4) DEFAULT NULL,
  `prediction_reason` TEXT DEFAULT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `FK_user_id` (`user_id`),
  KEY `IDX_consumption_time` (`consumption_time`),
  KEY `IDX_category` (`category`),
  KEY `IDX_mood` (`mood`),
  CONSTRAINT `FK_record_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消费记录表';

CREATE TABLE IF NOT EXISTS `model_training_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `training_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `total_records` INT NOT NULL DEFAULT 0,
  `training_records` INT NOT NULL DEFAULT 0,
  `test_records` INT NOT NULL DEFAULT 0,
  `accuracy` DOUBLE DEFAULT NULL,
  `precision` DOUBLE DEFAULT NULL,
  `recall` DOUBLE DEFAULT NULL,
  `f1_score` DOUBLE DEFAULT NULL,
  `model_details` TEXT DEFAULT NULL,
  `feature_importance` TEXT DEFAULT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `FK_training_user` (`user_id`),
  KEY `IDX_training_time` (`training_time`),
  CONSTRAINT `FK_training_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='模型训练记录表';

CREATE TABLE IF NOT EXISTS `weekly_report` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `start_date` DATE NOT NULL,
  `end_date` DATE NOT NULL,
  `week_number` INT NOT NULL,
  `total_amount` DECIMAL(10, 2) NOT NULL,
  `total_records` INT NOT NULL,
  `impulsive_count` INT NOT NULL DEFAULT 0,
  `impulsive_rate` DOUBLE DEFAULT 0,
  `category_stats` TEXT DEFAULT NULL,
  `mood_stats` TEXT DEFAULT NULL,
  `mood_sensitive_scenarios` TEXT DEFAULT NULL,
  `suggestions` TEXT DEFAULT NULL,
  `insights` TEXT DEFAULT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `FK_report_user` (`user_id`),
  KEY `IDX_start_date` (`start_date`),
  KEY `IDX_end_date` (`end_date`),
  CONSTRAINT `FK_report_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每周报告表';
