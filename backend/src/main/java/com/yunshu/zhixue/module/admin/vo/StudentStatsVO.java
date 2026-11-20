package com.yunshu.zhixue.module.admin.vo;

public record StudentStatsVO(
        long learningDays,
        long learnedCourseCount,
        long answeredCount,
        long interviewCount,
        long wrongQuestionCount
) {
}
