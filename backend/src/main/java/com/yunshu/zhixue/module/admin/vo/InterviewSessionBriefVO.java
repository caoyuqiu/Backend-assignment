package com.yunshu.zhixue.module.admin.vo;

import java.math.BigDecimal;
import java.time.Instant;

public record InterviewSessionBriefVO(
        String id,
        String subjectId,
        String subjectName,
        String difficulty,
        Integer questionCount,
        String status,
        BigDecimal totalScore,
        Instant startedAt,
        Instant endedAt
) {
}
