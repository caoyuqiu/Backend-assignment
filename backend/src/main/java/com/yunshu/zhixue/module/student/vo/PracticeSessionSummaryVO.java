package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 已交卷练习会话摘要。
 */
public record PracticeSessionSummaryVO(
        String id,
        String subjectId,
        String subjectName,
        String stageId,
        String stageName,
        String mode,
        int totalQuestions,
        int answeredCount,
        int correctCount,
        int wrongCount,
        int ungradedCount,
        int unansweredCount,
        BigDecimal score,
        BigDecimal maxScore,
        Instant startedAt,
        Instant completedAt,
        int durationSeconds
) {
}
