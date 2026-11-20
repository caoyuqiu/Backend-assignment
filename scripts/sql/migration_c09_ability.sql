-- ============================================================
-- C09 能力中心支撑变更
-- 1. 新增刷题逐次作答明细表，用于按全部有效作答统计维度分
-- 2. 将已有简答判分与客观题练习进度一次性补录为作答明细
-- 3. 补充 6 个能力维度的推荐阶段/课程映射测试数据
-- ============================================================

USE `yunshu_zhixue`;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `student_practice_attempts` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `student_id` BIGINT UNSIGNED NOT NULL,
  `question_id` BIGINT UNSIGNED NOT NULL,
  `dimension_id` BIGINT UNSIGNED NOT NULL COMMENT '作答时的能力维度快照',
  `question_type` VARCHAR(32) NOT NULL,
  `score` DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  `full_score` DECIMAL(5,2) NOT NULL,
  `is_correct` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否达到及格线：0否/1是',
  `grading_status` VARCHAR(20) NOT NULL DEFAULT 'graded' COMMENT '仅 graded 计入能力统计',
  `answered_at` DATETIME(3) NOT NULL COMMENT '作答时间',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_practice_attempts_student_dimension` (`student_id`,`dimension_id`),
  KEY `idx_practice_attempts_student_time` (`student_id`,`answered_at`),
  KEY `idx_practice_attempts_question` (`question_id`),
  CONSTRAINT `chk_practice_attempts_type` CHECK (`question_type` IN ('single_choice','multiple_choice','true_false','short_answer')),
  CONSTRAINT `chk_practice_attempts_is_correct` CHECK (`is_correct` IN (0,1)),
  CONSTRAINT `chk_practice_attempts_status` CHECK (`grading_status` IN ('graded','quota_exhausted','failed')),
  CONSTRAINT `chk_practice_attempts_full_score` CHECK (`full_score` > 0),
  CONSTRAINT `chk_practice_attempts_score` CHECK (`score` >= 0 AND `score` <= `full_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='刷题逐次作答明细；用于能力中心按全部有效作答统计';

-- 简答：已有判分记录逐条补录
INSERT INTO `student_practice_attempts`
  (`student_id`, `question_id`, `dimension_id`, `question_type`, `score`, `full_score`,
   `is_correct`, `grading_status`, `answered_at`, `created_at`, `updated_at`)
SELECT g.`student_id`, g.`question_id`, q.`dimension_id`, q.`question_type`, g.`score`, g.`full_score`,
       g.`is_correct`, g.`grading_status`, COALESCE(g.`graded_at`, g.`created_at`),
       g.`created_at`, g.`updated_at`
FROM `short_answer_gradings` g
JOIN `questions` q ON q.`id` = g.`question_id`
WHERE g.`grading_status` = 'graded'
  AND q.`dimension_id` IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM `student_practice_attempts` a
    WHERE a.`student_id` = g.`student_id`
      AND a.`question_id` = g.`question_id`
      AND a.`answered_at` = COALESCE(g.`graded_at`, g.`created_at`)
  );

-- 客观题：历史只有“最近一次是否答对”，按 0/100 折算补录一次
INSERT INTO `student_practice_attempts`
  (`student_id`, `question_id`, `dimension_id`, `question_type`, `score`, `full_score`,
   `is_correct`, `grading_status`, `answered_at`, `created_at`, `updated_at`)
SELECT sp.`student_id`, sp.`question_id`, q.`dimension_id`, q.`question_type`,
       CASE WHEN sp.`last_is_correct` = 1 THEN q.`full_score` ELSE 0 END,
       q.`full_score`, COALESCE(sp.`last_is_correct`, 0), 'graded',
       sp.`last_practiced_at`, sp.`first_practiced_at`, sp.`last_practiced_at`
FROM `student_practiced_questions` sp
JOIN `questions` q ON q.`id` = sp.`question_id`
WHERE q.`question_type` IN ('single_choice','multiple_choice','true_false')
  AND q.`dimension_id` IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM `student_practice_attempts` a
    WHERE a.`student_id` = sp.`student_id`
      AND a.`question_id` = sp.`question_id`
  );

-- 维度推荐映射测试数据：每个维度 2 个阶段 + 1 门课程
INSERT INTO `dimension_mappings` (`dimension_id`, `target_type`, `target_id`, `sort_order`) VALUES
  (1, 'stage', 11, 1),
  (1, 'stage', 6, 2),
  (1, 'course', 5, 3),
  (2, 'stage', 12, 1),
  (2, 'stage', 8, 2),
  (2, 'course', 9, 3),
  (3, 'stage', 17, 1),
  (3, 'stage', 19, 2),
  (3, 'course', 24, 3),
  (4, 'stage', 14, 1),
  (4, 'stage', 18, 2),
  (4, 'course', 18, 3),
  (5, 'stage', 13, 1),
  (5, 'stage', 21, 2),
  (5, 'course', 36, 3),
  (6, 'stage', 20, 1),
  (6, 'stage', 24, 2),
  (6, 'course', 46, 3)
ON DUPLICATE KEY UPDATE `sort_order` = VALUES(`sort_order`);
