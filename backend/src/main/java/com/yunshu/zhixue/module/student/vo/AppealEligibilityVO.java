package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

/**
 * 简答判分是否可申诉。
 */
public record AppealEligibilityVO(
        boolean eligible,
        String reason,
        Instant eligibleUntil,
        String existingAppealId
) {
}
