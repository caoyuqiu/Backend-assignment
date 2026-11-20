package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;

public record InterviewSessionSummaryVO(
        String id,
        String subjectId,
        String subjectName,
        String difficulty,
        int questionCount,
        String status,
        BigDecimal totalScore,
        Instant startedAt,
        Instant endedAt,
        String reportId
) {
}
