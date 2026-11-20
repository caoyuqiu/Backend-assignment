package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;

/**
 * 学员逐题练习记录摘要，用于后台学员详情。
 */
public record PracticedQuestionBriefVO(
        String questionId,
        String questionType,
        String stem,
        String subjectId,
        String subjectName,
        String stageId,
        String stageName,
        int practiceCount,
        Boolean lastIsCorrect,
        Instant lastPracticedAt
) {
}
