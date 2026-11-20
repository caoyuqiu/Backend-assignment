package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

/**
 * 个人中心资料。
 */
public record StudentProfileVO(
        String id,
        String phoneMasked,
        String nickname,
        String status,
        String recordingConsentStatus,
        Instant recordingConsentUpdatedAt,
        Instant termsAgreedAt,
        Instant createdAt,
        Instant lastLoginAt
) {
}
