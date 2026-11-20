package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;
import java.util.List;

public record CourseAdminVO(
        String id,
        String subjectId,
        String subjectName,
        List<String> subjectIds,
        List<String> subjectNames,
        String title,
        String bilibiliUrl,
        String upName,
        String durationText,
        String coverUrl,
        String description,
        String createdBy,
        Instant createdAt,
        Instant updatedAt,
        long routeReferenceCount,
        List<String> warnings
) {
}
