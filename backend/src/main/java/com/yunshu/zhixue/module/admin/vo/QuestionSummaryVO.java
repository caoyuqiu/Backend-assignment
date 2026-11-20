package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;

public record QuestionSummaryVO(
        String id,
        String stageId,
        String subjectId,
        String subjectName,
        String stageName,
        String questionType,
        String difficulty,
        String dimensionId,
        String dimensionName,
        String stem,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
}
