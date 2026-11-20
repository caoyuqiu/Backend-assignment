package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.Appeal;
import com.yunshu.zhixue.module.admin.entity.OperationLog;
import com.yunshu.zhixue.module.admin.mapper.AppealMapper;
import com.yunshu.zhixue.module.admin.mapper.DashboardMapper;
import com.yunshu.zhixue.module.admin.vo.DashboardOverviewVO;
import com.yunshu.zhixue.module.publicapi.entity.InterviewQuestion;
import com.yunshu.zhixue.module.publicapi.entity.Question;
import com.yunshu.zhixue.module.publicapi.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A02 数据看板聚合。
 */
@Service
@RequiredArgsConstructor
public class AdminDashboardService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final DashboardMapper dashboardMapper;
    private final QuestionMapper questionMapper;
    private final InterviewQuestionMapper interviewQuestionMapper;
    private final AppealMapper appealMapper;
    private final OperationLogService operationLogService;

    public DashboardOverviewVO overview(String dateFrom, String dateTo) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        LocalDate fromDate = parseDate(dateFrom, today.minusDays(6), "date_from");
        LocalDate toDate = parseDate(dateTo, today, "date_to");
        if (fromDate.isAfter(toDate)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "date_from 不能晚于 date_to");
        }
        if (ChronoUnit.DAYS.between(fromDate, toDate) > 366) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "统计区间不能超过 366 天");
        }
        LocalDateTime from = fromDate.atStartOfDay(BUSINESS_ZONE)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        LocalDateTime to = toDate.plusDays(1).atStartOfDay(BUSINESS_ZONE)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();

        Map<String, Object> retention = dashboardMapper.selectRetention(from, to);
        long registrationCount = longValue(retention.get("registration_count"));
        long nextDay = longValue(retention.get("next_day_count"));
        long sevenDay = longValue(retention.get("seven_day_count"));
        DashboardOverviewVO.UserMetrics userMetrics = new DashboardOverviewVO.UserMetrics(
                registrationCount,
                longValue(dashboardMapper.countDau(from, to)),
                ratio(nextDay, registrationCount),
                ratio(sevenDay, registrationCount)
        );

        DashboardOverviewVO.LearningMetrics learningMetrics = new DashboardOverviewVO.LearningMetrics(
                longValue(dashboardMapper.countPageViews(from, to)),
                longValue(dashboardMapper.countLearnedMarks(from, to)),
                longValue(dashboardMapper.countDistinctLearnedCourses(from, to))
        );

        Map<String, Object> practice = dashboardMapper.selectPracticeAggregate(from, to);
        long answeredCount = longValue(practice.get("answered_count"));
        long correctCount = longValue(practice.get("correct_count"));
        DashboardOverviewVO.PracticeMetrics practiceMetrics = new DashboardOverviewVO.PracticeMetrics(
                answeredCount,
                ratio(correctCount, answeredCount),
                new DashboardOverviewVO.WrongDistribution(
                        wrongSubjects(from, to),
                        wrongDimensions(from, to)
                )
        );

        Map<String, Object> interview = dashboardMapper.selectInterviewAggregate(from, to);
        DashboardOverviewVO.InterviewMetrics interviewMetrics = new DashboardOverviewVO.InterviewMetrics(
                longValue(interview.get("completed_count")),
                decimal(interview.get("average_score")),
                dimensionAverages(from, to)
        );

        DashboardOverviewVO.Trends trends = new DashboardOverviewVO.Trends(
                trend(fromDate, toDate, dashboardMapper.selectVisitTrend(from, to)),
                trend(fromDate, toDate, dashboardMapper.selectRegistrationTrend(from, to)),
                trend(fromDate, toDate, dashboardMapper.selectPracticeTrend(from, to)),
                trend(fromDate, toDate, dashboardMapper.selectInterviewTrend(from, to))
        );

        List<Map<String, Object>> distributionRows = dashboardMapper.selectStudentDistribution(
                LocalDateTime.now(ZoneOffset.UTC).minusDays(30));
        long activeStudents = longValue(dashboardMapper.countActiveStudents(
                LocalDateTime.now(ZoneOffset.UTC).minusDays(30)));
        List<DashboardOverviewVO.StudentDistributionItem> distributionItems = new ArrayList<>();
        for (Map<String, Object> row : distributionRows) {
            long count = longValue(row.get("student_count"));
            distributionItems.add(new DashboardOverviewVO.StudentDistributionItem(
                    text(row.get("subject_id")),
                    text(row.get("subject_name")),
                    count,
                    ratio(count, activeStudents)
            ));
        }
        DashboardOverviewVO.StudentDistribution distribution =
                new DashboardOverviewVO.StudentDistribution("active_subject", distributionItems);

        long questionPending = count(questionMapper.selectCount(new LambdaQueryWrapper<Question>()
                .eq(Question::getStatus, "pending_review")));
        long interviewPending = count(interviewQuestionMapper.selectCount(
                new LambdaQueryWrapper<InterviewQuestion>()
                        .eq(InterviewQuestion::getStatus, "pending_review")));
        long appealPending = count(appealMapper.selectCount(new LambdaQueryWrapper<Appeal>()
                .eq(Appeal::getStatus, "pending")));
        DashboardOverviewVO.PendingReview pendingReview = new DashboardOverviewVO.PendingReview(
                questionPending, interviewPending, appealPending,
                questionPending + interviewPending + appealPending);

        return new DashboardOverviewVO(
                new DashboardOverviewVO.Period(fromDate.toString(), toDate.toString()),
                userMetrics,
                learningMetrics,
                practiceMetrics,
                interviewMetrics,
                trends,
                distribution,
                pendingReview,
                operationLogService.list(null, null, null, null, null,
                        fromDate.toString(), toDate.toString(), 1, 10).getItems()
        );
    }

    private List<DashboardOverviewVO.WrongSubject> wrongSubjects(LocalDateTime from,
                                                                LocalDateTime to) {
        return dashboardMapper.selectWrongBySubject(from, to).stream()
                .map(row -> new DashboardOverviewVO.WrongSubject(
                        text(row.get("subject_id")),
                        text(row.get("subject_name")),
                        longValue(row.get("wrong_count"))))
                .toList();
    }

    private List<DashboardOverviewVO.WrongDimension> wrongDimensions(LocalDateTime from,
                                                                    LocalDateTime to) {
        return dashboardMapper.selectWrongByDimension(from, to).stream()
                .map(row -> new DashboardOverviewVO.WrongDimension(
                        text(row.get("dimension_id")),
                        text(row.get("dimension_name")),
                        longValue(row.get("wrong_count"))))
                .toList();
    }

    private List<DashboardOverviewVO.DimensionAverage> dimensionAverages(LocalDateTime from,
                                                                        LocalDateTime to) {
        return dashboardMapper.selectInterviewDimensionAverages(from, to).stream()
                .map(row -> new DashboardOverviewVO.DimensionAverage(
                        text(row.get("dimension_id")),
                        text(row.get("dimension_name")),
                        decimal(row.get("average_score")),
                        longValue(row.get("assessed_count"))))
                .toList();
    }

    private List<DashboardOverviewVO.TrendPoint> trend(LocalDate fromDate, LocalDate toDate,
                                                       List<Map<String, Object>> rows) {
        Map<LocalDate, Long> values = new HashMap<>();
        for (Map<String, Object> row : rows) {
            LocalDate date = date(row.get("date"));
            if (date != null) {
                values.put(date, longValue(row.get("value")));
            }
        }
        List<DashboardOverviewVO.TrendPoint> points = new ArrayList<>();
        LocalDate cursor = fromDate;
        while (!cursor.isAfter(toDate)) {
            points.add(new DashboardOverviewVO.TrendPoint(cursor.toString(),
                    values.getOrDefault(cursor, 0L)));
            cursor = cursor.plusDays(1);
        }
        return points;
    }

    private static LocalDate parseDate(String value, LocalDate defaultValue, String field) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, field + " 格式应为 YYYY-MM-DD");
        }
    }

    private static long count(Long value) {
        return value == null ? 0 : value;
    }

    private static long longValue(Object value) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static BigDecimal decimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        try {
            return new BigDecimal(String.valueOf(value)).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
    }

    private static BigDecimal ratio(long value, long total) {
        if (total <= 0) {
            return null;
        }
        return BigDecimal.valueOf(value)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDate date) {
            return date.toString();
        }
        return String.valueOf(value);
    }

    private static LocalDate date(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDate date) {
            return date;
        }
        if (value instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        try {
            return LocalDate.parse(String.valueOf(value));
        } catch (Exception e) {
            return null;
        }
    }
}
