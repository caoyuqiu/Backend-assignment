package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;
import java.util.List;

public record LearningRouteVO(
        String id,
        String subjectId,
        String subjectName,
        String name,
        String difficulty,
        String description,
        long courseCount,
        Instant createdAt,
        Instant updatedAt,
        List<RouteCourseVO> courses
) {
}
