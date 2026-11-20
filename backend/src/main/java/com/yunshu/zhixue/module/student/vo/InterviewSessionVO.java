package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;

public record InterviewSessionVO(
        String id,
        String clientSessionKey,
        String subjectId,
        String subjectName,
        String difficulty,
        int questionCount,
        boolean recordingConsent,
        String status,
        String quotaDate,
        Instant startedAt,
        Instant expiresAt,
        Instant endedAt,
        BigDecimal totalScore,
        String reportId
) {
}
