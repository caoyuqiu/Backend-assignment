package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;

/**
 * 综合维度得分：刷题与面试可用来源的简单平均；无来源数据时为 null。
 */
public record AbilityCompositeDimensionVO(
        String dimensionId,
        String code,
        String name,
        String color,
        BigDecimal score
) {
}
