package com.yunshu.zhixue.security;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 25 个固定权限点（与数据库 permissions 表及《01.功能模块梳理.md》8.2 节一致，编号已冻结）。
 */
@Getter
@AllArgsConstructor
public enum PermissionCode {

    DASHBOARD_VIEW("dashboard.view", "数据看板查看"),
    SUBJECT_MANAGE("subject.manage", "学科管理"),
    STAGE_MANAGE("stage.manage", "阶段管理"),
    COURSE_MANAGE("course.manage", "课程库管理"),
    COURSE_IMPORT("course.import", "课程导入"),
    QUESTION_VIEW("question.view", "刷题题库查看"),
    QUESTION_EDIT("question.edit", "刷题题目编辑"),
    QUESTION_REVIEW("question.review", "刷题题目审核"),
    INTERVIEW_QUESTION_VIEW("interview_question.view", "面试题库查看"),
    INTERVIEW_QUESTION_EDIT("interview_question.edit", "面试题目编辑"),
    INTERVIEW_QUESTION_REVIEW("interview_question.review", "面试题目审核"),
    KNOWLEDGE_BASE_MANAGE("knowledge_base.manage", "知识库管理"),
    KNOWLEDGE_BASE_IMPORT_INTERVIEW("knowledge_base.import_interview", "知识库导入面试题"),
    LEARNING_ROUTE_MANAGE("learning_route.manage", "学习路线管理"),
    ABILITY_DIMENSION_MANAGE("ability_dimension.manage", "能力维度管理"),
    DIMENSION_MAPPING_MANAGE("dimension_mapping.manage", "维度映射管理"),
    STUDENT_VIEW("student.view", "学员查看"),
    STUDENT_STATUS("student.status", "学员状态管理"),
    STUDENT_EXPORT_MASKED("student.export_masked", "学员脱敏导出"),
    STUDENT_EXPORT_PLAINTEXT_APPLY("student.export_plaintext.apply", "学员明文导出申请"),
    STUDENT_EXPORT_PLAINTEXT_APPROVE("student.export_plaintext.approve", "学员明文导出审批"),
    APPEAL_REVIEW("appeal.review", "批改复核"),
    ADMIN_USER_MANAGE("admin_user.manage", "后台账号管理"),
    ROLE_PERMISSION_MANAGE("role_permission.manage", "角色权限管理"),
    OPERATION_LOG_VIEW("operation_log.view", "操作日志查看");

    private final String code;
    private final String name;
}
