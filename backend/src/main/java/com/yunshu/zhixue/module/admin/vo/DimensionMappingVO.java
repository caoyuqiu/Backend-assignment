package com.yunshu.zhixue.module.admin.vo;

/**
 * 维度映射行。
 */
public record DimensionMappingVO(
        String id,
        String dimensionId,
        String dimensionName,
        String targetType,
        String targetId,
        String targetName,
        String subjectId,
        String subjectName,
        Integer sortOrder
) {
}
