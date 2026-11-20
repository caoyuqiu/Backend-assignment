package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;

/**
 * 薄弱维度：只包含有综合得分的维度，按综合分升序。
 */
public record AbilityWeakestDimensionVO(
        String dimensionId,
        String code,
        String name,
        String color,
        BigDecimal score,
        boolean hasPractice,
        boolean hasInterview
) {
}
