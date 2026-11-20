package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

/**
 * 学员站内消息。
 */
public record StudentMessageVO(
        String id,
        String messageType,
        String title,
        String content,
        String relatedType,
        String relatedId,
        boolean isRead,
        Instant readAt,
        Instant createdAt
) {
}
