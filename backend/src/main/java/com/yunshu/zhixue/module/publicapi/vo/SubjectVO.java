package com.yunshu.zhixue.module.publicapi.vo;

import com.yunshu.zhixue.module.publicapi.entity.Subject;

import java.time.Instant;
import java.time.ZoneOffset;

/**
 * 学科展示对象。注意：{@code id} 按 API 契约以字符串返回，避免 JS 精度丢失；
 * 时间以 UTC ISO 8601 返回。
 */
public record SubjectVO(
        String id,
        String name,
        String description,
        Integer sortOrder,
        Instant createdAt
) {
    public static SubjectVO from(Subject s) {
        return new SubjectVO(
                String.valueOf(s.getId()),
                s.getName(),
                s.getDescription(),
                s.getSortOrder(),
                s.getCreatedAt() == null ? null : s.getCreatedAt().toInstant(ZoneOffset.UTC)
        );
    }
}
