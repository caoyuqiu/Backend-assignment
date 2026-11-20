package com.yunshu.zhixue.module.student.vo;

/**
 * 练习结果中答错题目的维度分布。
 */
public record PracticeWeakDimensionVO(
        String dimensionId,
        String dimensionName,
        long wrongCount
) {
}
