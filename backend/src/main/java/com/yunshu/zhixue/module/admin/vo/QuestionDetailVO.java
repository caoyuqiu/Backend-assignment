package com.yunshu.zhixue.module.admin.vo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record QuestionDetailVO(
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
        String analysis,
        String referenceAnswer,
        BigDecimal fullScore,
        BigDecimal passRatio,
        String status,
        List<QuestionOptionVO> options,
        List<QuestionScoringPointVO> scoringPoints,
        String reviewRemark,
        String createdBy,
        String reviewedBy,
        Instant reviewedAt,
        Instant publishedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
