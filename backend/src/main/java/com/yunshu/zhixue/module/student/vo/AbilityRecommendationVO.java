package com.yunshu.zhixue.module.student.vo;

import java.util.List;

/**
 * 维度推荐详情。
 */
public record AbilityRecommendationVO(
        AbilityRecommendationDimensionVO dimension,
        List<AbilityRecommendationItemVO> items,
        String generalAdvice
) {
}
