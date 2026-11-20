package com.yunshu.zhixue.module.student.vo;

import java.util.List;

/**
 * C09 能力总览：刷题、面试、综合三类六维数据与薄弱维度。
 */
public record AbilityOverviewVO(
        List<AbilityPracticeDimensionVO> practice,
        List<AbilityInterviewDimensionVO> interview,
        List<AbilityCompositeDimensionVO> composite,
        List<AbilityWeakestDimensionVO> weakest,
        boolean dataSufficient
) {
}
