package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PracticeGradeVO(
        String questionId,
        String questionType,
        String gradingStatus,
        Boolean isCorrect,
        BigDecimal score,
        BigDecimal fullScore,
        BigDecimal passRatio,
        Object correctAnswer,
        String analysis,
        String referenceAnswer,
        String aiComment,
        List<PracticeHitPointVO> hitPoints,
        String shortAnswerGradingId,
        boolean quotaConsumed,
        PracticeQuotaVO quota,
        Instant appealEligibleUntil,
        boolean appealSubmitted
) {
}
