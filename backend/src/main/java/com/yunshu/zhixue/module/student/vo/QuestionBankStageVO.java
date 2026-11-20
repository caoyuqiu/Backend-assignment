package com.yunshu.zhixue.module.student.vo;

public record QuestionBankStageVO(
        String id,
        String subjectId,
        String name,
        String description,
        Integer sortOrder,
        long publishedQuestionCount,
        long practicedQuestionCount,
        int progressPercent
) {
}
