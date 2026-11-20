package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 学员端简答申诉摘要。
 */
public record AppealVO(
        String id,
        String shortAnswerGradingId,
        String questionId,
        String questionStem,
        String reason,
        String status,
        BigDecimal originalScore,
        boolean originalIsCorrect,
        BigDecimal revisedScore,
        Boolean revisedIsCorrect,
        String reviewComment,
        Instant reviewedAt,
        Instant createdAt
) {
}
