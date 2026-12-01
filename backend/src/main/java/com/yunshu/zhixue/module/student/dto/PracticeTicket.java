package com.yunshu.zhixue.module.student.dto;

import java.time.Instant;
import java.util.List;

/**
 * 练习票据内容，存放于 Redis，不落库。
 */
public record PracticeTicket(
        Long studentId,
        String clientSessionKey,
        Long subjectId,
        Long stageId,
        String mode,
        List<Long> questionIds,
        Instant expiresAt,
        String draftKey
) {
}
