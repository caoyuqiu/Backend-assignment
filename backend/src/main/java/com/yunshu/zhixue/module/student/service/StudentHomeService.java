package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.PracticeSession;
import com.yunshu.zhixue.module.admin.entity.StudentMessage;
import com.yunshu.zhixue.module.admin.mapper.CourseLearningRecordMapper;
import com.yunshu.zhixue.module.admin.mapper.InterviewSessionMapper;
import com.yunshu.zhixue.module.admin.mapper.PracticeSessionMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentLearningEventMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentMessageMapper;
import com.yunshu.zhixue.module.admin.mapper.WrongQuestionMapper;
import com.yunshu.zhixue.module.publicapi.entity.Stage;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.StageMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.module.student.entity.StudentAccount;
import com.yunshu.zhixue.module.student.mapper.StudentAccountMapper;
import com.yunshu.zhixue.module.student.mapper.StudentPracticeAttemptMapper;
import com.yunshu.zhixue.module.student.mapper.StudentPracticedQuestionMapper;
import com.yunshu.zhixue.module.student.vo.HomeStatsVO;
import com.yunshu.zhixue.module.student.vo.HomeStudentVO;
import com.yunshu.zhixue.module.student.vo.HomeTodoVO;
import com.yunshu.zhixue.module.student.vo.HotStageRow;
import com.yunshu.zhixue.module.student.vo.HotStageVO;
import com.yunshu.zhixue.module.student.vo.PracticeTrendRow;
import com.yunshu.zhixue.module.student.vo.PracticeTrendVO;
import com.yunshu.zhixue.module.student.vo.RecentPracticeVO;
import com.yunshu.zhixue.module.student.vo.StudentHomeVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学员登录首页聚合（C02）。
 */
@Service
@RequiredArgsConstructor
public class StudentHomeService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final StudentAccountMapper studentAccountMapper;
    private final StudentLearningEventMapper learningEventMapper;
    private final CourseLearningRecordMapper courseLearningRecordMapper;
    private final StudentPracticeAttemptMapper practiceAttemptMapper;
    private final InterviewSessionMapper interviewSessionMapper;
    private final WrongQuestionMapper wrongQuestionMapper;
    private final StudentMessageMapper messageMapper;
    private final PracticeSessionMapper practiceSessionMapper;
    private final StudentPracticedQuestionMapper practicedQuestionMapper;
    private final StageMapper stageMapper;
    private final SubjectMapper subjectMapper;
    private final QuestionMapper questionMapper;
    private final InterviewService interviewService;

    public StudentHomeVO home(Long studentId) {
        StudentAccount student = studentAccountMapper.selectById(studentId);
        if (student == null) {
            throw new BizException(ErrorCode.UNAUTHENTICATED);
        }
        long learningDays = value(learningEventMapper.countLearningDaysByStudent(studentId));
        long learnedCourses = value(courseLearningRecordMapper.countLearnedByStudent(studentId));
        long answeredCount = value(practiceAttemptMapper.countAnsweredByStudent(studentId));
        long interviewCount = value(interviewSessionMapper.countCompletedByStudent(studentId));
        long pendingWrong = value(wrongQuestionMapper.countPendingByStudent(studentId));
        long unreadMessages = value(messageMapper.selectCount(new LambdaQueryWrapper<StudentMessage>()
                .eq(StudentMessage::getStudentId, studentId)
                .eq(StudentMessage::getIsRead, 0)));
        HomeStatsVO stats = new HomeStatsVO(learningDays, learnedCourses, answeredCount,
                interviewCount, pendingWrong, unreadMessages);

        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        LocalDate startDate = today.minusDays(6);
        LocalDateTime trendFrom = startDate.atStartOfDay(BUSINESS_ZONE)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        Map<LocalDate, PracticeTrendRow> trendRows = practiceAttemptMapper
                .selectDailyTrend(studentId, trendFrom).stream()
                .collect(Collectors.toMap(PracticeTrendRow::getDate, Function.identity(), (a, b) -> a));
        List<PracticeTrendVO> trend = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate date = startDate.plusDays(i);
            PracticeTrendRow row = trendRows.get(date);
            trend.add(new PracticeTrendVO(date.toString(),
                    row == null ? 0 : value(row.getAnsweredCount()),
                    row == null ? 0 : value(row.getCorrectCount())));
        }

        List<HomeTodoVO> todos = new ArrayList<>();
        if (pendingWrong > 0) {
            todos.add(new HomeTodoVO("pending_wrong", pendingWrong, "/wrong-questions"));
        }
        if (unreadMessages > 0) {
            todos.add(new HomeTodoVO("unread_message", unreadMessages, "/messages"));
        }

        LocalDateTime hotFrom = LocalDateTime.now(ZoneOffset.UTC).minusDays(30);
        List<HotStageVO> hotStages = new ArrayList<>();
        for (HotStageRow row : practiceAttemptMapper.selectHotStages(hotFrom)) {
            Stage stage = row.getStageId() == null ? null : stageMapper.selectById(row.getStageId());
            if (stage == null) {
                continue;
            }
            Subject subject = stage.getSubjectId() == null ? null
                    : subjectMapper.selectById(stage.getSubjectId());
            hotStages.add(new HotStageVO(
                    stage.getSubjectId() == null ? null : String.valueOf(stage.getSubjectId()),
                    subject == null ? null : subject.getName(),
                    String.valueOf(stage.getId()),
                    stage.getName(),
                    value(questionMapper.countPublishedByStage(stage.getId())),
                    value(practicedQuestionMapper.countByStudentAndStage(studentId, stage.getId()))
            ));
        }

        return new StudentHomeVO(
                new HomeStudentVO(String.valueOf(student.getId()), student.getNickname()),
                stats,
                recentPractice(studentId),
                trend,
                todos,
                hotStages,
                interviewService.quota(studentId)
        );
    }

    private RecentPracticeVO recentPractice(Long studentId) {
        PracticeSession session = practiceSessionMapper.selectOne(
                new LambdaQueryWrapper<PracticeSession>()
                        .eq(PracticeSession::getStudentId, studentId)
                        .orderByDesc(PracticeSession::getCompletedAt)
                        .last("LIMIT 1"));
        if (session == null) {
            return null;
        }
        Stage stage = session.getStageId() == null ? null : stageMapper.selectById(session.getStageId());
        Subject subject = session.getSubjectId() == null ? null
                : subjectMapper.selectById(session.getSubjectId());
        return new RecentPracticeVO(
                String.valueOf(session.getId()),
                idString(session.getSubjectId()),
                subject == null ? null : subject.getName(),
                idString(session.getStageId()),
                stage == null ? null : stage.getName(),
                session.getScore(),
                session.getMaxScore(),
                toInstant(session.getCompletedAt())
        );
    }

    private static long value(Long value) {
        return value == null ? 0 : value;
    }

    private static String idString(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
