package com.yunshu.zhixue.module.student.vo;

public record InterviewQuotaVO(
        String quotaDate,
        int dailyLimit,
        long used,
        long remaining
) {
}
