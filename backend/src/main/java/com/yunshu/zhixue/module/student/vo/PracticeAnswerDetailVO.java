package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 练习结果中的逐题作答详情。
 */
public record PracticeAnswerDetailVO(
        String questionId,
        int questionOrder,
        String questionType,
        String dimensionId,
        String dimensionName,
        String stem,
        List<PracticeQuestionOptionVO> options,
        Object correctAnswer,
        String analysis,
        String referenceAnswer,
        Object studentAnswer,
        Boolean isCorrect,
        BigDecimal score,
        BigDecimal fullScore,
        BigDecimal passRatio,
        String gradingStatus,
        String shortAnswerGradingId,
        String aiComment,
        List<PracticeHitPointVO> hitPoints,
        Instant answeredAt,
        Instant gradedAt,
        AppealBriefVO appeal
) {
}
