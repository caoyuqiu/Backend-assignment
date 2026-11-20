package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 同方向同难度上一场报告对比。
 */
public record InterviewHistoryComparisonVO(
        String previousReportId,
        BigDecimal previousTotalScore,
        BigDecimal scoreDelta,
        List<DimensionDelta> dimensionDeltas
) {
    public record DimensionDelta(
            String dimensionId,
            BigDecimal previousScore,
            BigDecimal currentScore,
            BigDecimal delta
    ) {
    }
}
