package com.yunshu.zhixue.module.student.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 刷题维度聚合的中间结果，不直接返回前端。
 */
@Data
public class AbilityPracticeScoreRow {

    private Long dimensionId;
    private Long answeredCount;
    private BigDecimal score;
}
