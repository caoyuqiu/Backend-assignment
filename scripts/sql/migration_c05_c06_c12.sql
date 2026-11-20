-- ============================================================
-- C05 刷题完整化 / C06 错题本 / C11 消息 / C12 申诉 支撑变更
-- 1. 刷题作答明细增加练习会话键与简答判分关联，支持同场同题幂等和申诉改分回写
-- 2. 旧数据按简答判分时间回填 grading_id
-- ============================================================

USE `yunshu_zhixue`;
SET NAMES utf8mb4;

ALTER TABLE `student_practice_attempts`
  ADD COLUMN `client_session_key` VARCHAR(64) NULL COMMENT '练习客户端会话键；用于同场同题幂等' AFTER `student_id`,
  ADD COLUMN `short_answer_grading_id` BIGINT UNSIGNED NULL COMMENT '简答判分记录ID；申诉改分时回写' AFTER `question_type`,
  ADD UNIQUE KEY `uk_practice_attempts_session_question` (`student_id`,`client_session_key`,`question_id`),
  ADD KEY `idx_practice_attempts_short_grading` (`short_answer_grading_id`);

UPDATE `student_practice_attempts` a
JOIN `short_answer_gradings` g
  ON g.`student_id` = a.`student_id`
 AND g.`question_id` = a.`question_id`
 AND g.`graded_at` = a.`answered_at`
SET a.`short_answer_grading_id` = g.`id`
WHERE a.`short_answer_grading_id` IS NULL;
