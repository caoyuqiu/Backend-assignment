package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 申诉详情中的原判分信息。
 */
public record AppealGradingVO(
        String id,
        BigDecimal score,
        BigDecimal fullScore,
        BigDecimal passRatio,
        Boolean isCorrect,
        String gradingStatus,
        String aiComment,
        List<PracticeHitPointVO> hitPoints,
        Instant gradedAt
) {
}
