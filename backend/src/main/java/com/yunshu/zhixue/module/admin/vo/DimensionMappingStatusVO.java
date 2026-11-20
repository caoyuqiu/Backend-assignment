package com.yunshu.zhixue.module.admin.vo;

/**
 * 能力维度的映射配置状态。
 */
public record DimensionMappingStatusVO(
        String dimensionId,
        String dimensionName,
        boolean configured,
        long mappingCount
) {
}
