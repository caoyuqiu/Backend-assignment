package com.yunshu.zhixue.module.admin.vo;

public record SubjectAdminVO(
        String id,
        String name,
        String description,
        Integer sortOrder,
        long stageCount,
        long publishedQuestionCount,
        long publishedInterviewQuestionCount
) {
}
