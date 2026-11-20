package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;

public record StudentInfoVO(
        String id,
        String phoneMasked,
        String nickname,
        String status,
        String recordingConsentStatus,
        Instant createdAt,
        Instant lastLoginAt,
        Instant disabledAt,
        String disabledReason,
        Instant cancelRequestedAt,
        Instant cancelEffectiveAt
) {
}
