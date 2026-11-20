package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

public record OAuthBindVO(
        StudentAccountVO student,
        Instant sessionExpiresAt,
        String csrfToken,
        String accountAction
) {
}
