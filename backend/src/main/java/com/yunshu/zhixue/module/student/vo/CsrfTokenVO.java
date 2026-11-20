package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

public record CsrfTokenVO(
        String csrfToken,
        Instant expiresAt
) {
}
