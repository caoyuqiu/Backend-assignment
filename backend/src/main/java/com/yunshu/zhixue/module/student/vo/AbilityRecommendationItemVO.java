package com.yunshu.zhixue.module.student.vo;

/**
 * 维度推荐项：阶段或课程。
 */
public record AbilityRecommendationItemVO(
        String targetType,
        String targetId,
        String name,
        String subjectId,
        String subjectName,
        boolean sameSubject,
        String description,
        String coverUrl,
        Long publishedQuestionCount
) {
}
