package com.yunshu.zhixue.module.admin.vo;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;

/**
 * A02 数据看板响应。
 */
public record DashboardOverviewVO(
        Period period,
        UserMetrics userMetrics,
        LearningMetrics learningMetrics,
        PracticeMetrics practiceMetrics,
        InterviewMetrics interviewMetrics,
        Trends trends,
        StudentDistribution studentDistribution,
        PendingReview pendingReview,
        List<OperationLogVO> recentOperations
) {
    public record Period(String dateFrom, String dateTo) {
    }

    public record UserMetrics(
            long registrationCount,
            long dau,
            BigDecimal nextDayRetentionRate,
            BigDecimal sevenDayRetentionRate
    ) {
    }

    public record LearningMetrics(
            long pageViews,
            long learnedMarkCount,
            long distinctLearnedCourseCount
    ) {
    }

    public record PracticeMetrics(
            long answeredCount,
            BigDecimal correctRate,
            WrongDistribution wrongDistribution
    ) {
    }

    public record WrongDistribution(
            List<WrongSubject> bySubject,
            List<WrongDimension> byDimension
    ) {
    }

    public record WrongSubject(String subjectId, String subjectName, long wrongCount) {
    }

    public record WrongDimension(String dimensionId, String dimensionName, long wrongCount) {
    }

    public record InterviewMetrics(
            long completedSessionCount,
            BigDecimal averageScore,
            List<DimensionAverage> dimensionAverages
    ) {
    }

    public record DimensionAverage(
            String dimensionId,
            String dimensionName,
            BigDecimal averageScore,
            long assessedCount
    ) {
    }

    public record Trends(
            @JsonProperty("visits_7d") List<TrendPoint> visits7d,
            @JsonProperty("registrations_7d") List<TrendPoint> registrations7d,
            @JsonProperty("practice_7d") List<TrendPoint> practice7d,
            @JsonProperty("interviews_7d") List<TrendPoint> interviews7d
    ) {
    }

    public record TrendPoint(String date, long value) {
    }

    public record StudentDistribution(
            String basis,
            List<StudentDistributionItem> items
    ) {
    }

    public record StudentDistributionItem(
            String subjectId,
            String subjectName,
            long studentCount,
            BigDecimal percent
    ) {
    }

    public record PendingReview(
            long questionCount,
            long interviewQuestionCount,
            long appealCount,
            long total
    ) {
    }
}
