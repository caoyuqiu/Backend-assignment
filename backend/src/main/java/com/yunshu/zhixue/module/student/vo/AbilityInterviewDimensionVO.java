package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;

/**
 * 面试来源的维度得分；未考察维度 score 为 null。
 */
public record AbilityInterviewDimensionVO(
        String dimensionId,
        String code,
        String name,
        String color,
        BigDecimal score,
        long questionCount
) {
}
