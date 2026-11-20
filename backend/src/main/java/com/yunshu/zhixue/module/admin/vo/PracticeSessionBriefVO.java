package com.yunshu.zhixue.module.admin.vo;

import java.math.BigDecimal;
import java.time.Instant;

public record PracticeSessionBriefVO(
        String id,
        String subjectId,
        String subjectName,
        String stageId,
        String stageName,
        Integer totalQuestions,
        Integer answeredCount,
        Integer correctCount,
        Integer wrongCount,
        BigDecimal score,
        BigDecimal maxScore,
        Instant completedAt
) {
}
