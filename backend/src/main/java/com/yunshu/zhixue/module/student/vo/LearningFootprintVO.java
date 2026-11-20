package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

public record LearningFootprintVO(
        String footprintId,
        String courseId,
        Instant clickedAt
) {
}
