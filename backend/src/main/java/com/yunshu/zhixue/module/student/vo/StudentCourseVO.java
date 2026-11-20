package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

public record StudentCourseVO(
        String id,
        String subjectId,
        String title,
        String bilibiliUrl,
        String upName,
        String durationText,
        String coverUrl,
        String description,
        Integer sortOrder,
        boolean learned,
        Instant learnedAt
) {
}
