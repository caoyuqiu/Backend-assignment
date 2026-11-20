package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;

/**
 * 学员列表摘要（手机号脱敏）。
 */
public record StudentAdminSummaryVO(
        String id,
        String phoneMasked,
        String nickname,
        String status,
        Instant createdAt,
        Instant lastLoginAt,
        long learningDays,
        long answeredCount,
        long interviewCount
) {
}
