package com.yunshu.zhixue.module.admin.vo;

import java.util.List;

/**
 * 维度映射列表与 6 个维度的配置状态。
 */
public record DimensionMappingListVO(
        List<DimensionMappingVO> items,
        List<DimensionMappingStatusVO> dimensionStatus
) {
}
