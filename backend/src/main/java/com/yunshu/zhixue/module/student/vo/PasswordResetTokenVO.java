package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

public record PasswordResetTokenVO(
        String resetToken,
        Instant expiresAt
) {
}
