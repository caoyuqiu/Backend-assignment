package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;

public record InterviewAnswerVO(
        String interviewQuestionId,
        BigDecimal score,
        String aiComment,
        Instant answeredAt,
        Instant gradedAt,
        InterviewQuotaVO quota
) {
}
