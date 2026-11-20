package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;

public record AdminUserVO(
        String id,
        String username,
        String displayName,
        String roleId,
        String roleCode,
        String roleName,
        String status,
        Integer failedLoginAttempts,
        Instant lockedUntil,
        Instant lastLoginAt,
        Instant createdAt
) {
}
