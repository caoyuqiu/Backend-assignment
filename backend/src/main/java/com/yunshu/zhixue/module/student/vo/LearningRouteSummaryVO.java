package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

public record LearningRouteSummaryVO(
        String id,
        String subjectId,
        String subjectName,
        String name,
        String difficulty,
        String description,
        long courseCount,
        long learnedCourseCount,
        int progressPercent,
        Instant createdAt
) {
}
