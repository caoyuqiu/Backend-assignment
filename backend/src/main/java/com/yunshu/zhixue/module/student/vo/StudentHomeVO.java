package com.yunshu.zhixue.module.student.vo;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record StudentHomeVO(
        HomeStudentVO student,
        HomeStatsVO stats,
        RecentPracticeVO recentPractice,
        @JsonProperty("practice_trend_7d") List<PracticeTrendVO> practiceTrend7d,
        List<HomeTodoVO> todos,
        List<HotStageVO> hotStages,
        InterviewQuotaVO interviewEntry
) {
}
