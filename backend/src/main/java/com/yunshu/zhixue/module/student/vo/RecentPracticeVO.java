package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;

public record RecentPracticeVO(
        String sessionId,
        String subjectId,
        String subjectName,
        String stageId,
        String stageName,
        BigDecimal score,
        BigDecimal maxScore,
        Instant completedAt
) {
}
