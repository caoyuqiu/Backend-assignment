package com.yunshu.zhixue.module.student.vo;

/**
 * 错题统计。
 */
public record WrongQuestionStatsVO(
        long pendingReview,
        long mastered,
        long removed,
        ErrorLevelCounts errorLevels
) {
    public record ErrorLevelCounts(long light, long medium, long heavy) {
    }
}
