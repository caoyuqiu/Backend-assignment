package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;

public record InterviewReportDimensionVO(
        String dimensionId,
        String code,
        String name,
        String color,
        BigDecimal score,
        int questionCount,
        boolean assessed
) {
}
