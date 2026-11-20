package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

/**
 * 错题摘要。
 */
public record WrongQuestionVO(
        String id,
        String questionId,
        String questionType,
        String stem,
        String subjectId,
        String subjectName,
        String stageId,
        String stageName,
        String dimensionId,
        String dimensionName,
        String status,
        String errorLevel,
        int wrongCount,
        int consecutiveCorrectCount,
        Instant lastWrongAt,
        Instant lastCorrectAt,
        Instant masteredAt,
        Instant removedAt,
        boolean questionAvailable
) {
}
