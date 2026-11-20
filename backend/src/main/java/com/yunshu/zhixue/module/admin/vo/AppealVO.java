package com.yunshu.zhixue.module.admin.vo;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 申诉主记录。
 */
public record AppealVO(
        String id,
        String studentId,
        String shortAnswerGradingId,
        String questionId,
        String reason,
        String status,
        BigDecimal originalScore,
        boolean originalIsCorrect,
        BigDecimal revisedScore,
        Boolean revisedIsCorrect,
        String reviewerId,
        String reviewComment,
        Instant reviewedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
