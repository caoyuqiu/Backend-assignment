package com.yunshu.zhixue.module.student.vo;

public record HotStageVO(
        String subjectId,
        String subjectName,
        String stageId,
        String stageName,
        long publishedQuestionCount,
        long practicedQuestionCount
) {
}
