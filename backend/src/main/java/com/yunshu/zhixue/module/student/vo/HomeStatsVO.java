package com.yunshu.zhixue.module.student.vo;

public record HomeStatsVO(
        long learningDays,
        long learnedCourseCount,
        long answeredCount,
        long interviewCount,
        long pendingWrongCount,
        long unreadMessageCount
) {
}
