package com.yunshu.zhixue.module.admin.vo;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 申诉详情中的 AI 判分记录。
 */
public record AppealGradingVO(
        String id,
        BigDecimal score,
        BigDecimal fullScore,
        BigDecimal passRatio,
        boolean isCorrect,
        String aiComment,
        Object hitPoints,
        Instant gradedAt,
        Instant createdAt
) {
}
