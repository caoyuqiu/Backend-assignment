package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

/**
 * 登录/注册返回的学员摘要，手机号脱敏。
 */
public record StudentAccountVO(
        String id,
        String phoneMasked,
        String nickname,
        String status,
        String recordingConsentStatus,
        Instant createdAt
) {
}
