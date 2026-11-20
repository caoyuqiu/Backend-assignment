package com.yunshu.zhixue.module.admin.vo;

public record StageAdminVO(
        String id,
        String subjectId,
        String name,
        String description,
        Integer sortOrder,
        long publishedQuestionCount
) {
}
