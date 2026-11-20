package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;

public record FootprintBriefVO(
        String id,
        String courseId,
        String courseTitle,
        String subjectId,
        String subjectName,
        Instant clickedAt,
        boolean courseDeleted
) {
}
