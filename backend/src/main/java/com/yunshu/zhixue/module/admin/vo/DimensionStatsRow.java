package com.yunshu.zhixue.module.admin.vo;

import lombok.Data;

/**
 * 按能力维度聚合的题目数量行。
 */
@Data
public class DimensionStatsRow {

    private Long dimensionId;
    private Long total;
}
