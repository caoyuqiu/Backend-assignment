package com.yunshu.zhixue.module.admin.vo;

/**
 * 管理端能力维度，附带刷题/面试题标注数量。
 */
public record AbilityDimensionAdminVO(
        String id,
        String code,
        String name,
        String description,
        String color,
        Integer sortOrder,
        long questionCount,
        long interviewQuestionCount
) {
}
