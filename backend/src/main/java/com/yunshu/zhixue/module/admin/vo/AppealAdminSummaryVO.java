package com.yunshu.zhixue.module.admin.vo;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 批改复核列表行。
 */
public record AppealAdminSummaryVO(
        String id,
        String studentId,
        String studentNickname,
        String questionId,
        String questionStem,
        BigDecimal originalScore,
        boolean originalIsCorrect,
        String status,
        Instant createdAt
) {
}
