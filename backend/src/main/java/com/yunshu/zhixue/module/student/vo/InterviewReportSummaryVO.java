package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 面试报告列表摘要。
 */
public record InterviewReportSummaryVO(
        String id,
        String interviewSessionId,
        String subjectId,
        String subjectName,
        String difficulty,
        BigDecimal totalScore,
        int dimensionCount,
        Instant generatedAt,
        boolean recordingAvailable
) {
}
