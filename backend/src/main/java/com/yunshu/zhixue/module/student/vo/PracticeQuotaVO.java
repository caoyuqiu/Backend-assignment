package com.yunshu.zhixue.module.student.vo;

/**
 * 简答判分每日额度。
 */
public record PracticeQuotaVO(
        String quotaDate,
        int dailyLimit,
        long used,
        long remaining
) {
}
