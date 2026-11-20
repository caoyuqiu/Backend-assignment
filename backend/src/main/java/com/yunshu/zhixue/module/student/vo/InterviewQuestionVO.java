package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;

public record InterviewQuestionVO(
        String interviewQuestionId,
        int questionOrder,
        String stem,
        String dimensionId,
        String dimensionName,
        String studentAnswer,
        String answerSource,
        BigDecimal score,
        String aiComment,
        Instant answeredAt,
        Instant gradedAt
) {
}
