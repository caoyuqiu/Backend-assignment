package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

/**
 * 单条消息已读结果。
 */
public record MessageReadVO(
        String messageId,
        boolean isRead,
        Instant readAt
) {
}
