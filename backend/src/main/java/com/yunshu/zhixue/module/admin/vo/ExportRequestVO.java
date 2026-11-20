package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;
import java.util.List;

/**
 * 学员导出申请视图。
 */
public record ExportRequestVO(
        String id,
        String exportType,
        String status,
        String requestedBy,
        String requestedByName,
        String approvedBy,
        String approvedByName,
        String purpose,
        List<String> fieldScope,
        Instant fileExpiresAt,
        long downloadCount,
        Instant lastDownloadedAt,
        Instant approvedAt,
        Instant createdAt
) {
}
