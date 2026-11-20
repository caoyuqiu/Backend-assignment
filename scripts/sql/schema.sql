-- ============================================================
-- 云枢智学 · 数据库建表脚本
-- 数据库：MySQL 8.0+
-- 字符集：utf8mb4 / utf8mb4_0900_ai_ci
-- 时间：DATETIME(3) 统一按 UTC 存储；业务日期（配额/统计）按 Asia/Shanghai 计算
-- 约束：统一使用自增 BIGINT 主键；不创建物理外键，逻辑关联由应用层维护
-- ============================================================

CREATE DATABASE IF NOT EXISTS `yunshu_zhixue`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE `yunshu_zhixue`;

SET NAMES utf8mb4;
SET time_zone = '+00:00';

-- ------------------------------------------------------------
-- 一、学员账号与行为
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `students` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '学员ID',
  `phone` VARCHAR(20) NOT NULL COMMENT '手机号，登录唯一标识',
  `password_hash` VARCHAR(255) NOT NULL COMMENT '密码哈希，不存明文',
  `nickname` VARCHAR(50) NOT NULL COMMENT '昵称',
  `status` VARCHAR(20) NOT NULL DEFAULT 'active' COMMENT '账号状态：active/disabled/cancelling',
  `phone_verified_at` DATETIME(3) NULL COMMENT '手机号验证时间',
  `terms_agreed_at` DATETIME(3) NOT NULL COMMENT '同意用户协议/隐私政策时间',
  `age_confirmed` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否勾选已满18岁：0否/1是',
  `recording_consent_status` VARCHAR(20) NOT NULL DEFAULT 'allowed' COMMENT '全局录音授权状态：allowed/withdrawn',
  `recording_consent_updated_at` DATETIME(3) NULL COMMENT '录音授权状态变更时间',
  `password_updated_at` DATETIME(3) NULL COMMENT '密码最近修改时间',
  `failed_login_attempts` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '连续密码错误次数',
  `locked_until` DATETIME(3) NULL COMMENT '密码错误锁定截止时间',
  `last_login_at` DATETIME(3) NULL COMMENT '最近登录时间',
  `disabled_at` DATETIME(3) NULL COMMENT '禁用时间',
  `disabled_reason` VARCHAR(255) NULL COMMENT '禁用原因',
  `cancel_requested_at` DATETIME(3) NULL COMMENT '注销申请时间',
  `cancel_effective_at` DATETIME(3) NULL COMMENT '注销生效时间（30天冷静期后）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_students_phone` (`phone`),
  KEY `idx_students_status` (`status`),
  KEY `idx_students_created_at` (`created_at`),
  KEY `idx_students_cancel_effective_at` (`cancel_effective_at`),
  CONSTRAINT `chk_students_status` CHECK (`status` IN ('active','disabled','cancelling')),
  CONSTRAINT `chk_students_age_confirmed` CHECK (`age_confirmed` IN (0,1)),
  CONSTRAINT `chk_students_recording_consent` CHECK (`recording_consent_status` IN ('allowed','withdrawn'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员账号';

CREATE TABLE IF NOT EXISTS `student_oauth_accounts` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL COMMENT '学员ID',
  `provider` VARCHAR(32) NOT NULL COMMENT '第三方平台：wechat/qq/github',
  `provider_account_id` VARCHAR(128) NOT NULL COMMENT '第三方账号唯一标识',
  `provider_union_id` VARCHAR(128) NULL COMMENT '第三方平台 union_id（如有）',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_oauth_provider_account` (`provider`,`provider_account_id`),
  UNIQUE KEY `uk_oauth_student_provider` (`student_id`,`provider`),
  KEY `idx_oauth_student_id` (`student_id`),
  CONSTRAINT `chk_oauth_provider` CHECK (`provider` IN ('wechat','qq','github'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员第三方账号绑定';

CREATE TABLE IF NOT EXISTS `student_login_logs` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `login_type` VARCHAR(20) NOT NULL COMMENT '登录方式：password/sms/oauth',
  `ip` VARCHAR(45) NULL COMMENT '登录IP',
  `user_agent` VARCHAR(512) NULL,
  `logged_in_at` DATETIME(3) NOT NULL COMMENT '登录成功时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_login_logs_student_time` (`student_id`,`logged_in_at`),
  KEY `idx_login_logs_time` (`logged_in_at`),
  CONSTRAINT `chk_login_logs_type` CHECK (`login_type` IN ('password','sms','oauth'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员登录日志，用于日活与安全排查';

CREATE TABLE IF NOT EXISTS `student_page_views` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NULL COMMENT '登录学员ID；游客为空',
  `visitor_key` VARCHAR(64) NULL COMMENT '游客匿名标识',
  `page_path` VARCHAR(255) NOT NULL COMMENT '学员端页面路径',
  `page_title` VARCHAR(100) NULL,
  `referrer` VARCHAR(500) NULL,
  `ip` VARCHAR(45) NULL,
  `user_agent` VARCHAR(512) NULL,
  `viewed_at` DATETIME(3) NOT NULL COMMENT '访问时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_page_views_time` (`viewed_at`),
  KEY `idx_page_views_student_time` (`student_id`,`viewed_at`),
  KEY `idx_page_views_visitor_time` (`visitor_key`,`viewed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员端页面访问PV';

CREATE TABLE IF NOT EXISTS `student_learning_events` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `event_type` VARCHAR(32) NOT NULL COMMENT '学习活动：practice_completed/interview_completed/course_marked_learned',
  `related_id` BIGINT UNSIGNED NULL COMMENT '关联练习会话/面试会话/课程ID',
  `occurred_at` DATETIME(3) NOT NULL COMMENT '活动发生时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_learning_events_student_time` (`student_id`,`occurred_at`),
  KEY `idx_learning_events_type_time` (`event_type`,`occurred_at`),
  KEY `idx_learning_events_related` (`related_id`),
  CONSTRAINT `chk_learning_events_type` CHECK (`event_type` IN ('practice_completed','interview_completed','course_marked_learned'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学习活动事件，用于学习天数与日活统计';

CREATE TABLE IF NOT EXISTS `student_password_reset_tokens` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `token_hash` CHAR(64) NOT NULL COMMENT '重置令牌哈希（SHA-256）',
  `expires_at` DATETIME(3) NOT NULL,
  `used_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_password_reset_token_hash` (`token_hash`),
  KEY `idx_password_reset_student_expires` (`student_id`,`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='找回密码短时令牌';

CREATE TABLE IF NOT EXISTS `sms_verification_codes` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `phone` VARCHAR(20) NOT NULL,
  `scene` VARCHAR(32) NOT NULL COMMENT '场景：register/login/reset_password/bind_phone',
  `code_hash` VARCHAR(128) NOT NULL COMMENT '验证码哈希',
  `request_date` DATE NOT NULL COMMENT '业务日期（Asia/Shanghai），用于每日10次频控',
  `expires_at` DATETIME(3) NOT NULL,
  `attempt_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '校验失败次数',
  `used_at` DATETIME(3) NULL,
  `ip` VARCHAR(45) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_sms_phone_scene_date` (`phone`,`scene`,`request_date`),
  KEY `idx_sms_expires` (`expires_at`),
  CONSTRAINT `chk_sms_scene` CHECK (`scene` IN ('register','login','reset_password','bind_phone'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='短信验证码，60秒1次、每日10次、失败5次失效';

-- ------------------------------------------------------------
-- 二、内容基础：学科、阶段、课程、路线
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `subjects` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(50) NOT NULL,
  `description` TEXT NULL,
  `sort_order` INT UNSIGNED NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_subjects_name` (`name`),
  UNIQUE KEY `uk_subjects_sort` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='8个固定学科，不允许新增/删除';

CREATE TABLE IF NOT EXISTS `stages` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `subject_id` BIGINT UNSIGNED NOT NULL,
  `name` VARCHAR(100) NOT NULL,
  `description` TEXT NULL,
  `sort_order` INT UNSIGNED NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stages_subject_name` (`subject_id`,`name`),
  UNIQUE KEY `uk_stages_subject_sort` (`subject_id`,`sort_order`),
  KEY `idx_stages_subject` (`subject_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学科阶段；删除前校验题目/路线引用';

CREATE TABLE IF NOT EXISTS `courses` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `subject_id` BIGINT UNSIGNED NOT NULL,
  `title` VARCHAR(200) NOT NULL,
  `bilibili_url` VARCHAR(500) NOT NULL COMMENT 'B站外链',
  `up_name` VARCHAR(100) NULL,
  `duration_text` VARCHAR(50) NULL COMMENT '课程时长展示文本',
  `cover_url` VARCHAR(500) NULL,
  `description` TEXT NULL,
  `created_by` BIGINT UNSIGNED NULL COMMENT '后台账号ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  `deleted_at` DATETIME(3) NULL COMMENT '软删除时间',
  PRIMARY KEY (`id`),
  KEY `idx_courses_subject_deleted` (`subject_id`,`deleted_at`),
  KEY `idx_courses_deleted` (`deleted_at`),
  KEY `idx_courses_title` (`title`),
  KEY `idx_courses_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='课程库；courses.subject_id 为主学科，可关联多个学科，软删除';

CREATE TABLE IF NOT EXISTS `course_subjects` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `course_id` BIGINT UNSIGNED NOT NULL,
  `subject_id` BIGINT UNSIGNED NOT NULL,
  `sort_order` INT UNSIGNED NOT NULL DEFAULT 0,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_course_subjects_course_subject` (`course_id`,`subject_id`),
  KEY `idx_course_subjects_subject` (`subject_id`,`course_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='课程与学科多对多关联';

CREATE TABLE IF NOT EXISTS `learning_routes` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `subject_id` BIGINT UNSIGNED NOT NULL,
  `name` VARCHAR(100) NOT NULL,
  `difficulty` VARCHAR(20) NOT NULL COMMENT 'easy/medium/hard',
  `description` TEXT NULL,
  `created_by` BIGINT UNSIGNED NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  `deleted_at` DATETIME(3) NULL COMMENT '软删除时间',
  PRIMARY KEY (`id`),
  KEY `idx_routes_subject_deleted` (`subject_id`,`deleted_at`),
  KEY `idx_routes_deleted` (`deleted_at`),
  CONSTRAINT `chk_routes_difficulty` CHECK (`difficulty` IN ('easy','medium','hard'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学习路线；一条路线只属一个学科，软删除';

CREATE TABLE IF NOT EXISTS `route_courses` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `route_id` BIGINT UNSIGNED NOT NULL,
  `course_id` BIGINT UNSIGNED NOT NULL,
  `sort_order` INT UNSIGNED NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_route_courses_route_course` (`route_id`,`course_id`),
  UNIQUE KEY `uk_route_courses_route_sort` (`route_id`,`sort_order`),
  KEY `idx_route_courses_course` (`course_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='路线课程顺序；应用层校验课程与路线同学科';

CREATE TABLE IF NOT EXISTS `course_learning_records` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `course_id` BIGINT UNSIGNED NOT NULL,
  `is_learned` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否手动标记已学：0否/1是',
  `learned_at` DATETIME(3) NULL COMMENT '最近一次标记已学时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_course_learning_student_course` (`student_id`,`course_id`),
  KEY `idx_course_learning_course` (`course_id`,`is_learned`),
  KEY `idx_course_learning_student` (`student_id`,`is_learned`),
  CONSTRAINT `chk_course_learning_is_learned` CHECK (`is_learned` IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员课程已学标记当前状态';

CREATE TABLE IF NOT EXISTS `learning_footprints` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `course_id` BIGINT UNSIGNED NOT NULL,
  `clicked_at` DATETIME(3) NOT NULL COMMENT '点击去学习时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_footprints_student_time` (`student_id`,`clicked_at`),
  KEY `idx_footprints_course_time` (`course_id`,`clicked_at`),
  KEY `idx_footprints_time` (`clicked_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='课程学习足迹，保留1年，不计入学习天数';

-- ------------------------------------------------------------
-- 三、题库、知识库、能力维度
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `questions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `stage_id` BIGINT UNSIGNED NOT NULL,
  `question_type` VARCHAR(32) NOT NULL COMMENT 'single_choice/multiple_choice/true_false/short_answer',
  `difficulty` VARCHAR(20) NOT NULL COMMENT 'easy/medium/hard',
  `dimension_id` BIGINT UNSIGNED NOT NULL COMMENT '能力维度ID',
  `stem` TEXT NOT NULL COMMENT '题干',
  `analysis` TEXT NULL COMMENT '解析',
  `reference_answer` TEXT NULL COMMENT '简答题参考答案',
  `full_score` DECIMAL(5,2) NOT NULL DEFAULT 10.00 COMMENT '本题满分',
  `pass_ratio` DECIMAL(5,2) NOT NULL DEFAULT 60.00 COMMENT '简答及格线百分比，默认60',
  `status` VARCHAR(20) NOT NULL DEFAULT 'pending_review' COMMENT 'pending_review/published/rejected/offline',
  `review_remark` VARCHAR(500) NULL COMMENT '审核驳回原因',
  `created_by` BIGINT UNSIGNED NULL COMMENT '后台账号ID',
  `reviewed_by` BIGINT UNSIGNED NULL COMMENT '审核后台账号ID',
  `reviewed_at` DATETIME(3) NULL,
  `published_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_questions_stage_status_dim` (`stage_id`,`status`,`dimension_id`),
  KEY `idx_questions_status_difficulty` (`status`,`difficulty`),
  KEY `idx_questions_dimension` (`dimension_id`),
  KEY `idx_questions_created` (`created_at`),
  CONSTRAINT `chk_questions_type` CHECK (`question_type` IN ('single_choice','multiple_choice','true_false','short_answer')),
  CONSTRAINT `chk_questions_difficulty` CHECK (`difficulty` IN ('easy','medium','hard')),
  CONSTRAINT `chk_questions_status` CHECK (`status` IN ('pending_review','published','rejected','offline')),
  CONSTRAINT `chk_questions_full_score` CHECK (`full_score` > 0),
  CONSTRAINT `chk_questions_pass_ratio` CHECK (`pass_ratio` >= 0 AND `pass_ratio` <= 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='刷题题目；必须挂阶段并标注能力维度';

CREATE TABLE IF NOT EXISTS `question_options` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `question_id` BIGINT UNSIGNED NOT NULL,
  `option_key` VARCHAR(10) NOT NULL COMMENT '选项标识，如A/B/C/D或正确/错误',
  `content` TEXT NOT NULL,
  `is_correct` TINYINT UNSIGNED NOT NULL DEFAULT 0,
  `sort_order` INT UNSIGNED NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_question_options_key` (`question_id`,`option_key`),
  UNIQUE KEY `uk_question_options_sort` (`question_id`,`sort_order`),
  KEY `idx_question_options_correct` (`question_id`,`is_correct`),
  CONSTRAINT `chk_question_options_is_correct` CHECK (`is_correct` IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='刷题题目选项';

CREATE TABLE IF NOT EXISTS `question_scoring_points` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `question_id` BIGINT UNSIGNED NOT NULL,
  `content` VARCHAR(500) NOT NULL COMMENT '采分点内容',
  `score` DECIMAL(5,2) NOT NULL COMMENT '采分点分值',
  `sort_order` INT UNSIGNED NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scoring_points_sort` (`question_id`,`sort_order`),
  KEY `idx_scoring_points_question` (`question_id`),
  CONSTRAINT `chk_scoring_points_score` CHECK (`score` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='简答题采分点；分值之和应等于题目满分';

CREATE TABLE IF NOT EXISTS `interview_questions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `subject_id` BIGINT UNSIGNED NOT NULL,
  `difficulty` VARCHAR(20) NOT NULL,
  `dimension_id` BIGINT UNSIGNED NOT NULL,
  `stem` TEXT NOT NULL,
  `reference_points` TEXT NULL COMMENT '参考要点',
  `status` VARCHAR(20) NOT NULL DEFAULT 'pending_review',
  `source_type` VARCHAR(20) NOT NULL DEFAULT 'manual' COMMENT 'manual/knowledge_base',
  `source_draft_id` BIGINT UNSIGNED NULL COMMENT '知识库切题草稿ID',
  `review_remark` VARCHAR(500) NULL,
  `created_by` BIGINT UNSIGNED NULL,
  `reviewed_by` BIGINT UNSIGNED NULL,
  `reviewed_at` DATETIME(3) NULL,
  `published_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_interview_questions_filter` (`subject_id`,`difficulty`,`status`,`dimension_id`),
  KEY `idx_interview_questions_status` (`status`,`created_at`),
  KEY `idx_interview_questions_dimension` (`dimension_id`),
  CONSTRAINT `chk_interview_questions_difficulty` CHECK (`difficulty` IN ('easy','medium','hard')),
  CONSTRAINT `chk_interview_questions_status` CHECK (`status` IN ('pending_review','published','rejected','offline')),
  CONSTRAINT `chk_interview_questions_source` CHECK (`source_type` IN ('manual','knowledge_base'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试题目；必须标注难度与能力维度';

CREATE TABLE IF NOT EXISTS `knowledge_bases` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `subject_id` BIGINT UNSIGNED NOT NULL,
  `name` VARCHAR(100) NOT NULL,
  `description` TEXT NULL,
  `created_by` BIGINT UNSIGNED NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_knowledge_bases_subject_name` (`subject_id`,`name`),
  KEY `idx_knowledge_bases_subject` (`subject_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='知识库；每个知识库绑定一个学科';

CREATE TABLE IF NOT EXISTS `knowledge_documents` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `knowledge_base_id` BIGINT UNSIGNED NOT NULL,
  `file_name` VARCHAR(255) NOT NULL,
  `file_type` VARCHAR(32) NOT NULL COMMENT 'markdown/text',
  `file_size_bytes` INT UNSIGNED NOT NULL COMMENT '文件大小，最大5242880',
  `content` MEDIUMTEXT NOT NULL COMMENT '文档原文',
  `parse_status` VARCHAR(20) NOT NULL DEFAULT 'pending' COMMENT 'pending/parsed/failed',
  `parse_error` VARCHAR(500) NULL,
  `uploaded_by` BIGINT UNSIGNED NULL,
  `uploaded_at` DATETIME(3) NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_knowledge_documents_base_time` (`knowledge_base_id`,`uploaded_at`),
  KEY `idx_knowledge_documents_parse_status` (`parse_status`),
  CONSTRAINT `chk_knowledge_documents_type` CHECK (`file_type` IN ('markdown','text')),
  CONSTRAINT `chk_knowledge_documents_size` CHECK (`file_size_bytes` > 0 AND `file_size_bytes` <= 5242880),
  CONSTRAINT `chk_knowledge_documents_parse_status` CHECK (`parse_status` IN ('pending','parsed','failed'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='知识库文档；仅Markdown/文本，单文件不超过5MB';

CREATE TABLE IF NOT EXISTS `knowledge_question_drafts` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `document_id` BIGINT UNSIGNED NOT NULL,
  `title` VARCHAR(255) NULL COMMENT '切题标题，可能为空；无标题时整篇作为一条草稿',
  `content` MEDIUMTEXT NOT NULL COMMENT '标题下正文',
  `default_subject_id` BIGINT UNSIGNED NOT NULL,
  `default_difficulty` VARCHAR(20) NOT NULL,
  `default_dimension_id` BIGINT UNSIGNED NOT NULL,
  `sort_order` INT UNSIGNED NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'draft' COMMENT 'draft/imported/discarded',
  `imported_interview_question_id` BIGINT UNSIGNED NULL COMMENT '确认入库后的面试题ID',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_knowledge_drafts_document_sort` (`document_id`,`sort_order`),
  KEY `idx_knowledge_drafts_document_status` (`document_id`,`status`),
  KEY `idx_knowledge_drafts_imported` (`imported_interview_question_id`),
  CONSTRAINT `chk_knowledge_drafts_difficulty` CHECK (`default_difficulty` IN ('easy','medium','hard')),
  CONSTRAINT `chk_knowledge_drafts_status` CHECK (`status` IN ('draft','imported','discarded'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='知识库切题草稿；导入前可逐题调整';

CREATE TABLE IF NOT EXISTS `ability_dimensions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(32) NOT NULL COMMENT '稳定编码',
  `name` VARCHAR(50) NOT NULL,
  `description` VARCHAR(255) NULL,
  `color` VARCHAR(20) NOT NULL,
  `sort_order` INT UNSIGNED NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ability_dimensions_code` (`code`),
  UNIQUE KEY `uk_ability_dimensions_name` (`name`),
  UNIQUE KEY `uk_ability_dimensions_sort` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='全局6个能力维度，不可增删/排序';

CREATE TABLE IF NOT EXISTS `dimension_mappings` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `dimension_id` BIGINT UNSIGNED NOT NULL,
  `target_type` VARCHAR(20) NOT NULL COMMENT 'stage/course',
  `target_id` BIGINT UNSIGNED NOT NULL COMMENT '阶段ID或课程ID',
  `sort_order` INT UNSIGNED NOT NULL DEFAULT 0,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dimension_mappings_target` (`dimension_id`,`target_type`,`target_id`),
  KEY `idx_dimension_mappings_dimension` (`dimension_id`,`target_type`,`sort_order`),
  KEY `idx_dimension_mappings_target` (`target_type`,`target_id`),
  CONSTRAINT `chk_dimension_mappings_target_type` CHECK (`target_type` IN ('stage','course'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='能力维度到推荐课程/阶段的映射';

-- ------------------------------------------------------------
-- 四、刷题记录、简答判分、错题本
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `practice_sessions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `client_session_key` VARCHAR(64) NOT NULL COMMENT '客户端会话键，用于幂等提交',
  `mode` VARCHAR(20) NOT NULL COMMENT 'sequence/random/wrong_review/single_wrong',
  `subject_id` BIGINT UNSIGNED NULL COMMENT '混合错题重练时可为空',
  `stage_id` BIGINT UNSIGNED NULL COMMENT '混合错题重练时可为空',
  `total_questions` INT UNSIGNED NOT NULL,
  `answered_count` INT UNSIGNED NOT NULL DEFAULT 0,
  `correct_count` INT UNSIGNED NOT NULL DEFAULT 0,
  `wrong_count` INT UNSIGNED NOT NULL DEFAULT 0,
  `ungraded_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '额度耗尽/判分失败等未判分数量',
  `unanswered_count` INT UNSIGNED NOT NULL DEFAULT 0,
  `score` DECIMAL(8,2) NOT NULL DEFAULT 0.00 COMMENT '已判分得分合计',
  `max_score` DECIMAL(8,2) NOT NULL DEFAULT 0.00 COMMENT '题目满分合计',
  `started_at` DATETIME(3) NOT NULL,
  `completed_at` DATETIME(3) NOT NULL,
  `duration_seconds` INT UNSIGNED NOT NULL DEFAULT 0,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_practice_sessions_client_key` (`client_session_key`),
  KEY `idx_practice_sessions_student_time` (`student_id`,`completed_at`),
  KEY `idx_practice_sessions_stage_time` (`stage_id`,`completed_at`),
  KEY `idx_practice_sessions_subject_time` (`subject_id`,`completed_at`),
  KEY `idx_practice_sessions_completed` (`completed_at`),
  CONSTRAINT `chk_practice_sessions_mode` CHECK (`mode` IN ('sequence','random','wrong_review','single_wrong')),
  CONSTRAINT `chk_practice_sessions_total_questions` CHECK (`total_questions` > 0),
  CONSTRAINT `chk_practice_sessions_counts` CHECK (`answered_count` + `unanswered_count` = `total_questions`),
  CONSTRAINT `chk_practice_sessions_graded_counts` CHECK (`correct_count` + `wrong_count` + `ungraded_count` = `answered_count`),
  CONSTRAINT `chk_practice_sessions_score` CHECK (`score` >= 0 AND `score` <= `max_score`),
  CONSTRAINT `chk_practice_sessions_time` CHECK (`completed_at` >= `started_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='已完成的练习会话；未完成进度只存浏览器本地';

CREATE TABLE IF NOT EXISTS `practice_answers` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `practice_session_id` BIGINT UNSIGNED NOT NULL,
  `question_id` BIGINT UNSIGNED NOT NULL,
  `question_order` INT UNSIGNED NOT NULL,
  `question_type` VARCHAR(32) NOT NULL,
  `dimension_id` BIGINT UNSIGNED NOT NULL,
  `question_snapshot` JSON NOT NULL COMMENT '题目完整快照：题干/选项/正确答案/解析/采分点等',
  `student_answer` JSON NULL COMMENT '学员答案；未作答为空',
  `is_correct` TINYINT UNSIGNED NULL COMMENT '是否答对；未作答/未判分为空',
  `score` DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  `full_score` DECIMAL(5,2) NOT NULL,
  `pass_ratio` DECIMAL(5,2) NOT NULL DEFAULT 60.00,
  `grading_status` VARCHAR(20) NOT NULL COMMENT 'graded/quota_exhausted/failed/unanswered',
  `short_answer_grading_id` BIGINT UNSIGNED NULL COMMENT '简答判分记录ID',
  `ai_comment` TEXT NULL,
  `hit_points` JSON NULL COMMENT '采分点命中情况',
  `answered_at` DATETIME(3) NULL,
  `graded_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_practice_answers_session_question` (`practice_session_id`,`question_id`),
  UNIQUE KEY `uk_practice_answers_session_order` (`practice_session_id`,`question_order`),
  UNIQUE KEY `uk_practice_answers_short_grading` (`short_answer_grading_id`),
  KEY `idx_practice_answers_question` (`question_id`),
  KEY `idx_practice_answers_dimension` (`dimension_id`),
  CONSTRAINT `chk_practice_answers_type` CHECK (`question_type` IN ('single_choice','multiple_choice','true_false','short_answer')),
  CONSTRAINT `chk_practice_answers_is_correct` CHECK (`is_correct` IS NULL OR `is_correct` IN (0,1)),
  CONSTRAINT `chk_practice_answers_grading_status` CHECK (`grading_status` IN ('graded','quota_exhausted','failed','unanswered')),
  CONSTRAINT `chk_practice_answers_full_score` CHECK (`full_score` > 0),
  CONSTRAINT `chk_practice_answers_score` CHECK (`score` >= 0 AND `score` <= `full_score`),
  CONSTRAINT `chk_practice_answers_pass_ratio` CHECK (`pass_ratio` >= 0 AND `pass_ratio` <= 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='练习逐题作答与判分明细；保存完整题目快照';

CREATE TABLE IF NOT EXISTS `student_practiced_questions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `question_id` BIGINT UNSIGNED NOT NULL,
  `practice_count` INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '累计作答次数',
  `last_is_correct` TINYINT UNSIGNED NULL COMMENT '最近一次是否答对：0否/1是',
  `first_practiced_at` DATETIME(3) NOT NULL COMMENT '首次作答时间',
  `last_practiced_at` DATETIME(3) NOT NULL COMMENT '最近作答时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_practiced_question` (`student_id`,`question_id`),
  KEY `idx_practiced_student_time` (`student_id`,`last_practiced_at`),
  KEY `idx_practiced_question` (`question_id`),
  CONSTRAINT `chk_practiced_count` CHECK (`practice_count` > 0),
  CONSTRAINT `chk_practiced_last_correct` CHECK (`last_is_correct` IS NULL OR `last_is_correct` IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员已练题目去重记录；每作答一题即时更新，用于题库进度';

CREATE TABLE IF NOT EXISTS `student_practice_attempts` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `client_session_key` VARCHAR(64) NULL COMMENT '练习客户端会话键；用于同场同题幂等',
  `question_id` BIGINT UNSIGNED NOT NULL,
  `dimension_id` BIGINT UNSIGNED NOT NULL COMMENT '作答时的能力维度快照',
  `question_type` VARCHAR(32) NOT NULL,
  `short_answer_grading_id` BIGINT UNSIGNED NULL COMMENT '简答判分记录ID；申诉改分时回写',
  `score` DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  `full_score` DECIMAL(5,2) NOT NULL,
  `is_correct` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否达到及格线：0否/1是',
  `grading_status` VARCHAR(20) NOT NULL DEFAULT 'graded' COMMENT '仅 graded 计入能力统计',
  `answered_at` DATETIME(3) NOT NULL COMMENT '作答时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_practice_attempts_session_question` (`student_id`,`client_session_key`,`question_id`),
  KEY `idx_practice_attempts_student_dimension` (`student_id`,`dimension_id`),
  KEY `idx_practice_attempts_student_time` (`student_id`,`answered_at`),
  KEY `idx_practice_attempts_question` (`question_id`),
  KEY `idx_practice_attempts_short_grading` (`short_answer_grading_id`),
  CONSTRAINT `chk_practice_attempts_type` CHECK (`question_type` IN ('single_choice','multiple_choice','true_false','short_answer')),
  CONSTRAINT `chk_practice_attempts_is_correct` CHECK (`is_correct` IN (0,1)),
  CONSTRAINT `chk_practice_attempts_status` CHECK (`grading_status` IN ('graded','quota_exhausted','failed')),
  CONSTRAINT `chk_practice_attempts_full_score` CHECK (`full_score` > 0),
  CONSTRAINT `chk_practice_attempts_score` CHECK (`score` >= 0 AND `score` <= `full_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='刷题逐次作答明细；用于能力中心按全部有效作答统计';

CREATE TABLE IF NOT EXISTS `short_answer_gradings` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `question_id` BIGINT UNSIGNED NOT NULL,
  `client_session_key` VARCHAR(64) NOT NULL COMMENT '所属客户端练习会话键',
  `answer_text` TEXT NOT NULL,
  `score` DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  `full_score` DECIMAL(5,2) NOT NULL,
  `pass_ratio` DECIMAL(5,2) NOT NULL DEFAULT 60.00,
  `is_correct` TINYINT UNSIGNED NOT NULL DEFAULT 0,
  `grading_status` VARCHAR(20) NOT NULL COMMENT 'graded/quota_exhausted/failed',
  `quota_consumed` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '本次是否消耗当日简答额度；系统失败/额度耗尽为0',
  `ai_comment` TEXT NULL,
  `hit_points` JSON NULL,
  `quota_date` DATE NOT NULL COMMENT '业务日期（Asia/Shanghai）',
  `graded_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_short_gradings_student_date` (`student_id`,`quota_date`),
  KEY `idx_short_gradings_student_time` (`student_id`,`created_at`),
  KEY `idx_short_gradings_question` (`question_id`),
  KEY `idx_short_gradings_client_session` (`client_session_key`),
  CONSTRAINT `chk_short_gradings_status` CHECK (`grading_status` IN ('graded','quota_exhausted','failed')),
  CONSTRAINT `chk_short_gradings_quota_consumed` CHECK (`quota_consumed` IN (0,1)),
  CONSTRAINT `chk_short_gradings_is_correct` CHECK (`is_correct` IN (0,1)),
  CONSTRAINT `chk_short_gradings_full_score` CHECK (`full_score` > 0),
  CONSTRAINT `chk_short_gradings_score` CHECK (`score` >= 0 AND `score` <= `full_score`),
  CONSTRAINT `chk_short_gradings_pass_ratio` CHECK (`pass_ratio` >= 0 AND `pass_ratio` <= 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='简答逐题判分记录；用于每日50题额度与申诉';

CREATE TABLE IF NOT EXISTS `wrong_questions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `question_id` BIGINT UNSIGNED NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'pending_review' COMMENT 'pending_review/mastered/removed',
  `wrong_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '累计答错次数',
  `consecutive_correct_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '连续答对次数',
  `last_wrong_at` DATETIME(3) NULL,
  `last_correct_at` DATETIME(3) NULL,
  `mastered_at` DATETIME(3) NULL,
  `removed_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wrong_questions_student_question` (`student_id`,`question_id`),
  KEY `idx_wrong_questions_student_status` (`student_id`,`status`,`last_wrong_at`),
  KEY `idx_wrong_questions_question` (`question_id`),
  CONSTRAINT `chk_wrong_questions_status` CHECK (`status` IN ('pending_review','mastered','removed'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='错题本；错误等级由累计答错次数计算';

-- ------------------------------------------------------------
-- 五、AI 面试、报告、录音
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `interview_sessions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `client_session_key` VARCHAR(64) NOT NULL COMMENT '客户端会话键，用于恢复与幂等',
  `subject_id` BIGINT UNSIGNED NOT NULL COMMENT '技术方向',
  `difficulty` VARCHAR(20) NOT NULL,
  `question_count` INT UNSIGNED NOT NULL COMMENT '3/5/8/10/15',
  `recording_consent` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '本场是否同意录音',
  `recording_consent_at` DATETIME(3) NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'in_progress' COMMENT 'in_progress/completed/voided',
  `quota_date` DATE NOT NULL COMMENT '业务日期（Asia/Shanghai），用于每日5次额度',
  `started_at` DATETIME(3) NOT NULL,
  `expires_at` DATETIME(3) NOT NULL COMMENT '会话失效时间，默认开始后7天',
  `ended_at` DATETIME(3) NULL,
  `total_score` DECIMAL(5,2) NULL COMMENT '有数据维度平均分',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_sessions_client_key` (`client_session_key`),
  KEY `idx_interview_sessions_student_time` (`student_id`,`started_at`),
  KEY `idx_interview_sessions_status_expires` (`status`,`expires_at`),
  KEY `idx_interview_sessions_subject_difficulty` (`subject_id`,`difficulty`,`started_at`),
  KEY `idx_interview_sessions_quota_date` (`quota_date`),
  CONSTRAINT `chk_interview_sessions_difficulty` CHECK (`difficulty` IN ('easy','medium','hard')),
  CONSTRAINT `chk_interview_sessions_count` CHECK (`question_count` IN (3,5,8,10,15)),
  CONSTRAINT `chk_interview_sessions_consent` CHECK (`recording_consent` IN (0,1)),
  CONSTRAINT `chk_interview_sessions_status` CHECK (`status` IN ('in_progress','completed','voided')),
  CONSTRAINT `chk_interview_sessions_expires` CHECK (`expires_at` > `started_at`),
  CONSTRAINT `chk_interview_sessions_total_score` CHECK (`total_score` IS NULL OR (`total_score` >= 0 AND `total_score` <= 100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI面试会话；点击开始即占用当日额度';

CREATE TABLE IF NOT EXISTS `interview_session_questions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `interview_session_id` BIGINT UNSIGNED NOT NULL,
  `interview_question_id` BIGINT UNSIGNED NOT NULL,
  `dimension_id` BIGINT UNSIGNED NOT NULL,
  `question_order` INT UNSIGNED NOT NULL,
  `stem_snapshot` TEXT NOT NULL,
  `reference_points_snapshot` TEXT NULL,
  `student_answer` TEXT NULL,
  `answer_source` VARCHAR(20) NULL COMMENT 'text/voice',
  `score` DECIMAL(3,1) NULL COMMENT '0-10分',
  `ai_comment` TEXT NULL,
  `answered_at` DATETIME(3) NULL,
  `graded_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_session_questions_order` (`interview_session_id`,`question_order`),
  UNIQUE KEY `uk_interview_session_questions_question` (`interview_session_id`,`interview_question_id`),
  KEY `idx_interview_session_questions_dimension` (`dimension_id`),
  CONSTRAINT `chk_interview_session_questions_source` CHECK (`answer_source` IS NULL OR `answer_source` IN ('text','voice')),
  CONSTRAINT `chk_interview_session_questions_score` CHECK (`score` IS NULL OR (`score` >= 0 AND `score` <= 10))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试逐题快照、作答与评分';

CREATE TABLE IF NOT EXISTS `interview_reports` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `interview_session_id` BIGINT UNSIGNED NOT NULL,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `subject_id` BIGINT UNSIGNED NOT NULL,
  `difficulty` VARCHAR(20) NOT NULL,
  `total_score` DECIMAL(5,2) NOT NULL COMMENT '有数据维度平均分',
  `dimension_count` INT UNSIGNED NOT NULL COMMENT '有数据维度数量',
  `strengths` TEXT NULL,
  `weaknesses` TEXT NULL,
  `improvement_suggestions` TEXT NULL,
  `ability_suggestions` TEXT NULL,
  `generated_at` DATETIME(3) NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_reports_session` (`interview_session_id`),
  KEY `idx_interview_reports_student_time` (`student_id`,`generated_at`),
  KEY `idx_interview_reports_subject_difficulty` (`subject_id`,`difficulty`,`generated_at`),
  CONSTRAINT `chk_interview_reports_total_score` CHECK (`total_score` >= 0 AND `total_score` <= 100),
  CONSTRAINT `chk_interview_reports_dimension_count` CHECK (`dimension_count` BETWEEN 0 AND 6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试报告；永久保留';

CREATE TABLE IF NOT EXISTS `interview_report_dimensions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `report_id` BIGINT UNSIGNED NOT NULL,
  `dimension_id` BIGINT UNSIGNED NOT NULL,
  `score` DECIMAL(5,2) NOT NULL COMMENT '0-100',
  `question_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '该维度题目数',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_report_dimensions` (`report_id`,`dimension_id`),
  KEY `idx_interview_report_dimensions_dimension` (`dimension_id`),
  CONSTRAINT `chk_interview_report_dimensions_score` CHECK (`score` >= 0 AND `score` <= 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试报告六维得分；未考察维度不写入';

CREATE TABLE IF NOT EXISTS `interview_recordings` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `interview_session_id` BIGINT UNSIGNED NOT NULL,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `storage_url` VARCHAR(1000) NOT NULL,
  `duration_seconds` INT UNSIGNED NOT NULL DEFAULT 0,
  `file_size_bytes` BIGINT UNSIGNED NULL,
  `expires_at` DATETIME(3) NOT NULL COMMENT '录音到期时间，默认创建后90天',
  `deleted_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_interview_recordings_session` (`interview_session_id`),
  KEY `idx_interview_recordings_student_expires` (`student_id`,`expires_at`),
  KEY `idx_interview_recordings_expires` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='面试录音；保留90天，仅本人回放';

-- ------------------------------------------------------------
-- 六、申诉、消息
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `appeals` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `short_answer_grading_id` BIGINT UNSIGNED NOT NULL COMMENT '被申诉的简答判分记录',
  `question_id` BIGINT UNSIGNED NOT NULL,
  `reason` TEXT NOT NULL COMMENT '申诉理由，必填',
  `status` VARCHAR(20) NOT NULL DEFAULT 'pending' COMMENT 'pending/approved/rejected',
  `original_score` DECIMAL(5,2) NOT NULL,
  `original_is_correct` TINYINT UNSIGNED NOT NULL,
  `revised_score` DECIMAL(5,2) NULL,
  `revised_is_correct` TINYINT UNSIGNED NULL,
  `reviewer_id` BIGINT UNSIGNED NULL COMMENT '复核后台账号ID',
  `review_comment` TEXT NULL COMMENT '复核意见，必填（应用层校验）',
  `reviewed_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_appeals_short_grading` (`short_answer_grading_id`),
  KEY `idx_appeals_student_status` (`student_id`,`status`,`created_at`),
  KEY `idx_appeals_status_time` (`status`,`created_at`),
  KEY `idx_appeals_reviewer` (`reviewer_id`),
  CONSTRAINT `chk_appeals_status` CHECK (`status` IN ('pending','approved','rejected')),
  CONSTRAINT `chk_appeals_original_correct` CHECK (`original_is_correct` IN (0,1)),
  CONSTRAINT `chk_appeals_original_score` CHECK (`original_score` >= 0),
  CONSTRAINT `chk_appeals_revised_correct` CHECK (`revised_is_correct` IS NULL OR `revised_is_correct` IN (0,1)),
  CONSTRAINT `chk_appeals_revised_score` CHECK (`revised_score` IS NULL OR `revised_score` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='简答申诉；按每次判分记录限1次，7天内有效';

CREATE TABLE IF NOT EXISTS `student_messages` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `message_type` VARCHAR(20) NOT NULL COMMENT 'appeal_result/interview_report/system',
  `title` VARCHAR(100) NOT NULL,
  `content` TEXT NOT NULL,
  `related_type` VARCHAR(32) NULL,
  `related_id` BIGINT UNSIGNED NULL,
  `is_read` TINYINT UNSIGNED NOT NULL DEFAULT 0,
  `read_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_student_messages_student_read_time` (`student_id`,`is_read`,`created_at`),
  KEY `idx_student_messages_type_time` (`message_type`,`created_at`),
  CONSTRAINT `chk_student_messages_type` CHECK (`message_type` IN ('appeal_result','interview_report','system')),
  CONSTRAINT `chk_student_messages_is_read` CHECK (`is_read` IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内消息';

-- ------------------------------------------------------------
-- 七、后台账号、角色权限、审计、导出
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `admin_users` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `username` VARCHAR(50) NOT NULL,
  `password_hash` VARCHAR(255) NOT NULL,
  `display_name` VARCHAR(50) NOT NULL,
  `role_id` BIGINT UNSIGNED NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'active' COMMENT 'active/disabled',
  `failed_login_attempts` INT UNSIGNED NOT NULL DEFAULT 0,
  `locked_until` DATETIME(3) NULL,
  `last_login_at` DATETIME(3) NULL,
  `created_by` BIGINT UNSIGNED NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admin_users_username` (`username`),
  KEY `idx_admin_users_role_status` (`role_id`,`status`),
  CONSTRAINT `chk_admin_users_status` CHECK (`status` IN ('active','disabled'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='后台账号；一个账号一个内置角色';

CREATE TABLE IF NOT EXISTS `roles` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(32) NOT NULL COMMENT 'super_admin/content_reviewer/operator',
  `name` VARCHAR(50) NOT NULL,
  `description` VARCHAR(255) NULL,
  `is_system` TINYINT UNSIGNED NOT NULL DEFAULT 1,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_roles_code` (`code`),
  CONSTRAINT `chk_roles_is_system` CHECK (`is_system` IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='3个内置角色，不允许新增自定义角色';

CREATE TABLE IF NOT EXISTS `permissions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(64) NOT NULL COMMENT '权限点编码',
  `name` VARCHAR(50) NOT NULL,
  `description` VARCHAR(255) NULL,
  `sort_order` INT UNSIGNED NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_permissions_code` (`code`),
  UNIQUE KEY `uk_permissions_sort` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='25个固定权限点';

CREATE TABLE IF NOT EXISTS `role_permissions` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `role_id` BIGINT UNSIGNED NOT NULL,
  `permission_id` BIGINT UNSIGNED NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_permissions` (`role_id`,`permission_id`),
  KEY `idx_role_permissions_permission` (`permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色权限关联；超管固定全权限（应用层保证）';

CREATE TABLE IF NOT EXISTS `operation_logs` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `admin_user_id` BIGINT UNSIGNED NULL COMMENT '后台账号ID',
  `admin_role_code` VARCHAR(32) NOT NULL COMMENT '操作时角色快照',
  `action_type` VARCHAR(64) NOT NULL COMMENT '操作类型',
  `object_type` VARCHAR(64) NOT NULL COMMENT '对象类型',
  `object_id` VARCHAR(64) NULL COMMENT '对象ID或业务键',
  `result` VARCHAR(20) NOT NULL COMMENT 'success/failure',
  `ip` VARCHAR(45) NULL,
  `detail` JSON NULL COMMENT '操作详情、字段范围等',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_operation_logs_admin_time` (`admin_user_id`,`created_at`),
  KEY `idx_operation_logs_action_time` (`action_type`,`created_at`),
  KEY `idx_operation_logs_object` (`object_type`,`object_id`),
  KEY `idx_operation_logs_time` (`created_at`),
  CONSTRAINT `chk_operation_logs_result` CHECK (`result` IN ('success','failure'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='后台操作日志，保留180天';

CREATE TABLE IF NOT EXISTS `student_export_requests` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `export_type` VARCHAR(20) NOT NULL COMMENT 'masked/plaintext',
  `status` VARCHAR(20) NOT NULL DEFAULT 'pending' COMMENT 'pending/approved/rejected/expired',
  `requested_by` BIGINT UNSIGNED NOT NULL COMMENT '申请后台账号ID',
  `approved_by` BIGINT UNSIGNED NULL COMMENT '审批后台账号ID',
  `purpose` VARCHAR(500) NULL COMMENT '明文导出用途',
  `filters` JSON NULL COMMENT '申请时的筛选条件快照',
  `field_scope` JSON NOT NULL COMMENT '导出字段范围',
  `file_path` VARCHAR(1000) NULL,
  `file_expires_at` DATETIME(3) NULL COMMENT '文件有效期，默认24小时',
  `download_count` INT UNSIGNED NOT NULL DEFAULT 0,
  `last_downloaded_at` DATETIME(3) NULL,
  `approved_at` DATETIME(3) NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_export_requests_requester_time` (`requested_by`,`created_at`),
  KEY `idx_export_requests_status_time` (`status`,`created_at`),
  KEY `idx_export_requests_approver_time` (`approved_by`,`approved_at`),
  CONSTRAINT `chk_export_requests_type` CHECK (`export_type` IN ('masked','plaintext')),
  CONSTRAINT `chk_export_requests_status` CHECK (`status` IN ('pending','approved','rejected','expired')),
  CONSTRAINT `chk_export_requests_download_count` CHECK (`download_count` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员导出申请与明文导出审批；文件24小时、限下载1次（应用层）';

-- ============================================================
-- 八、固定初始化数据
-- ============================================================

INSERT IGNORE INTO `subjects` (`id`,`name`,`description`,`sort_order`) VALUES
  (1,'AI 应用与智能体开发','从 Prompt 工程到 Agent 编排，把大模型能力变成可上线的产品。',1),
  (2,'AI 大模型开发','微调、对齐、推理优化与模型评估的系统训练。',2),
  (3,'AI 具身智能机器人开发','让模型拥有身体：感知、决策与运动控制的协同。',3),
  (4,'AI 嵌入式 / 机器人开发','面向机器人场景的嵌入式系统、驱动与实时控制。',4),
  (5,'AI 测试','用 AI 提升测试效率，也测试 AI 系统本身。',5),
  (6,'AI 运维','AIOps、容器编排与智能告警的工程实践。',6),
  (7,'AI 视觉设计','AIGC 视觉工作流、品牌一致性与设计表达。',7),
  (8,'AI 视频与短剧创作','从脚本到成片：AI 视频生成与短剧工业化流程。',8);

INSERT IGNORE INTO `ability_dimensions` (`id`,`code`,`name`,`description`,`color`,`sort_order`) VALUES
  (1,'fundamentals','基础概念','对核心概念、术语与原理的掌握程度','#6366f1',1),
  (2,'technical_depth','技术深度','对技术细节、实现机制与边界的理解深度','#8b5cf6',2),
  (3,'engineering_practice','工程实践','把知识落到可运行、可维护方案的能力','#0891b2',3),
  (4,'problem_analysis','问题分析','定位问题、拆解问题与权衡取舍的能力','#059669',4),
  (5,'expression_logic','表达逻辑','结构化表达、条理清晰与重点突出','#d97706',5),
  (6,'project_experience','项目经验','真实项目中的落地经验与复盘能力','#dc2626',6);

INSERT IGNORE INTO `roles` (`id`,`code`,`name`,`description`,`is_system`) VALUES
  (1,'super_admin','超级管理员','拥有全部25项权限，不可取消',1),
  (2,'content_reviewer','内容审核','审核题库与处理简答申诉复核，按权限只审不改',1),
  (3,'operator','运营人员','录入与维护内容，查看/禁用学员，脱敏导出',1);

INSERT IGNORE INTO `permissions` (`id`,`code`,`name`,`description`,`sort_order`) VALUES
  (1,'dashboard.view','数据看板查看','查看四类运营指标',1),
  (2,'subject.manage','学科管理','编辑8个学科简介、排序',2),
  (3,'stage.manage','阶段管理','新增/编辑/排序阶段',3),
  (4,'course.manage','课程库管理','新增/编辑课程',4),
  (5,'course.import','课程导入','Excel批量导入课程',5),
  (6,'question.view','刷题题库查看','查看刷题题目列表与详情',6),
  (7,'question.edit','刷题题目编辑','新增/编辑刷题题目',7),
  (8,'question.review','刷题题目审核','审核通过/驳回/下架刷题题目',8),
  (9,'interview_question.view','面试题库查看','查看面试题目列表与详情',9),
  (10,'interview_question.edit','面试题目编辑','新增/编辑面试题目',10),
  (11,'interview_question.review','面试题目审核','审核通过/驳回/下架面试题目',11),
  (12,'knowledge_base.manage','知识库管理','新建知识库、上传文档、切题预览',12),
  (13,'knowledge_base.import_interview','知识库导入面试题','确认切题结果写入面试题库',13),
  (14,'learning_route.manage','学习路线管理','新建/编辑路线、调整课程顺序',14),
  (15,'ability_dimension.manage','能力维度管理','编辑维度名称/描述/颜色',15),
  (16,'dimension_mapping.manage','维度映射管理','维护维度到推荐课程/阶段',16),
  (17,'student.view','学员查看','查看学员列表与详情',17),
  (18,'student.status','学员状态管理','启用/禁用学员',18),
  (19,'student.export_masked','学员脱敏导出','导出默认脱敏的学员Excel',19),
  (20,'student.export_plaintext.apply','学员明文导出申请','提交手机号明文导出申请',20),
  (21,'student.export_plaintext.approve','学员明文导出审批','审批他人的明文导出申请',21),
  (22,'appeal.review','批改复核','处理简答申诉、改分/维持原分',22),
  (23,'admin_user.manage','后台账号管理','新增/编辑/启用/停用后台账号',23),
  (24,'role_permission.manage','角色权限管理','查看/调整角色权限',24),
  (25,'operation_log.view','操作日志查看','查询后台操作日志',25);

-- 超级管理员：全部25项
INSERT IGNORE INTO `role_permissions` (`role_id`,`permission_id`)
SELECT 1, `id` FROM `permissions`;

-- 内容审核：6/8/9/11/22
INSERT IGNORE INTO `role_permissions` (`role_id`,`permission_id`)
SELECT 2, `id` FROM `permissions` WHERE `id` IN (6,8,9,11,22);

-- 运营人员：1-7、9、10、12-19
INSERT IGNORE INTO `role_permissions` (`role_id`,`permission_id`)
SELECT 3, `id` FROM `permissions` WHERE `id` IN (1,2,3,4,5,6,7,9,10,12,13,14,15,16,17,18,19);

-- 初始后台账号不写入脚本，由部署初始化流程创建，避免默认密码进入代码库。
