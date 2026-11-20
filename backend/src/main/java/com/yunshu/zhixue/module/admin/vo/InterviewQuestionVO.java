package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;

/**
 * 面试题视图（列表与详情共用），字段与《04.API接口设计.md》8.6 节一致。
 */
public record InterviewQuestionVO(
        String id,
        String subjectId,
        String subjectName,
        String difficulty,
        String dimensionId,
        String dimensionName,
        String stem,
        String referencePoints,
        String status,
        String sourceType,
        String sourceDraftId,
        String reviewRemark,
        String createdBy,
        String reviewedBy,
        Instant reviewedAt,
        Instant publishedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
