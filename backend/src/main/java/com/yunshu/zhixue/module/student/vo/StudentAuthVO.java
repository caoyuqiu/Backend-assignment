package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

/**
 * 注册、登录、会话查询统一返回结构。
 */
public record StudentAuthVO(
        StudentAccountVO student,
        Instant sessionExpiresAt,
        String csrfToken
) {
}
