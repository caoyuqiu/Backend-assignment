package com.yunshu.zhixue.module.admin.vo;

import java.util.List;

public record CourseImportResult(
        int totalRows,
        int successCount,
        int failureCount,
        List<ImportRowError> errors,
        List<String> createdCourseIds
) {
}
