package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record InterviewReportVO(
        String id,
        String interviewSessionId,
        String subjectId,
        String subjectName,
        String difficulty,
        BigDecimal totalScore,
        int dimensionCount,
        List<InterviewReportDimensionVO> dimensions,
        List<InterviewReportQuestionVO> questions,
        String strengths,
        String weaknesses,
        String improvementSuggestions,
        String abilitySuggestions,
        Instant generatedAt,
        InterviewHistoryComparisonVO historyComparison
) {
}
