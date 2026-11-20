package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;

/**
 * 刷题来源的维度得分；未作答维度 score 为 null。
 */
public record AbilityPracticeDimensionVO(
        String dimensionId,
        String code,
        String name,
        String color,
        BigDecimal score,
        long answeredCount
) {
}
