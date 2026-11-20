package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;
import java.util.Map;

public record OperationLogVO(
        String id,
        String adminUserId,
        String adminUsername,
        String adminDisplayName,
        String adminRoleCode,
        String actionType,
        String objectType,
        String objectId,
        String result,
        String ip,
        Map<String, Object> detail,
        Instant createdAt
) {
}
