-- 学员明文导出审批演示数据
-- 仅用于本地开发演示；正式环境请勿导入。
SET NAMES utf8mb4;

-- 第二名超级管理员（停用，仅作为演示申请人，不能登录）
INSERT IGNORE INTO `admin_users`
  (`id`,`username`,`password_hash`,`display_name`,`role_id`,`status`,`failed_login_attempts`,`created_by`,`created_at`,`updated_at`)
SELECT 9001, 'export_demo', `password_hash`, '导出演示超管', 1, 'disabled', 0, 1, NOW(3), NOW(3)
FROM `admin_users` WHERE `id` = 1;

-- 由演示超管发起的待审批明文导出申请
INSERT IGNORE INTO `student_export_requests`
  (`id`,`export_type`,`status`,`requested_by`,`purpose`,`filters`,`field_scope`,`download_count`,`created_at`,`updated_at`)
VALUES
  (1, 'plaintext', 'pending', 9001, '演示：核对学员学习情况', '{}',
   '["nickname","phone","created_at","learning_days","answered_count","interview_count"]', 0, NOW(3), NOW(3));
