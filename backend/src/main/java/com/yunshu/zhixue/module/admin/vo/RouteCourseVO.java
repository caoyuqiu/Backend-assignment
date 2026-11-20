package com.yunshu.zhixue.module.admin.vo;

import java.util.List;

public record RouteCourseVO(
        String id,
        String title,
        String bilibiliUrl,
        String upName,
        String durationText,
        String coverUrl,
        List<String> subjectIds,
        List<String> subjectNames,
        int sortOrder
) {
}
