package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;

public record InterviewReportQuestionVO(
        String interviewQuestionId,
        int questionOrder,
        String stem,
        String studentAnswer,
        BigDecimal score,
        String aiComment,
        String dimensionId,
        String dimensionName,
        Instant answeredAt
) {
}
