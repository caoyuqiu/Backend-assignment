package com.yunshu.zhixue.module.admin.vo;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 申诉详情中的练习作答。
 */
public record AppealPracticeAnswerVO(
        String id,
        String practiceSessionId,
        Object studentAnswer,
        Boolean isCorrect,
        BigDecimal score,
        String gradingStatus,
        String aiComment,
        Object hitPoints,
        Instant answeredAt,
        Instant gradedAt
) {
}
