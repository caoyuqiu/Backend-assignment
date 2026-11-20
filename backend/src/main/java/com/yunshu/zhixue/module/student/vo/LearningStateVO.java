package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

public record LearningStateVO(
        String courseId,
        boolean learned,
        Instant learnedAt
) {
}
