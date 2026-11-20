package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.StudentStatusRequest;
import com.yunshu.zhixue.module.admin.entity.InterviewSession;
import com.yunshu.zhixue.module.admin.entity.LearningFootprint;
import com.yunshu.zhixue.module.admin.entity.PracticeSession;
import com.yunshu.zhixue.module.admin.entity.Student;
import com.yunshu.zhixue.module.admin.mapper.CourseLearningRecordMapper;
import com.yunshu.zhixue.module.admin.mapper.InterviewSessionMapper;
import com.yunshu.zhixue.module.admin.mapper.LearningFootprintMapper;
import com.yunshu.zhixue.module.admin.mapper.PracticeSessionMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentLearningEventMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentMapper;
import com.yunshu.zhixue.module.admin.mapper.WrongQuestionMapper;
import com.yunshu.zhixue.module.admin.vo.FootprintBriefVO;
import com.yunshu.zhixue.module.admin.vo.InterviewSessionBriefVO;
import com.yunshu.zhixue.module.admin.vo.PracticeSessionBriefVO;
import com.yunshu.zhixue.module.admin.vo.PracticedQuestionBriefVO;
import com.yunshu.zhixue.module.admin.vo.StudentAdminSummaryVO;
import com.yunshu.zhixue.module.admin.vo.StudentDetailVO;
import com.yunshu.zhixue.module.admin.vo.StudentInfoVO;
import com.yunshu.zhixue.module.admin.vo.StudentStatsVO;
import com.yunshu.zhixue.module.publicapi.entity.Course;
import com.yunshu.zhixue.module.publicapi.entity.Question;
import com.yunshu.zhixue.module.publicapi.entity.Stage;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.CourseMapper;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.StageMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.module.student.entity.StudentPracticedQuestion;
import com.yunshu.zhixue.module.student.mapper.StudentPracticedQuestionMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学员管理（A11）：列表、详情、启用/禁用、脱敏导出。
 */
@Service
@RequiredArgsConstructor
public class StudentAdminService {

    private final StudentMapper studentMapper;
    private final StudentLearningEventMapper learningEventMapper;
    private final CourseLearningRecordMapper courseLearningRecordMapper;
    private final PracticeSessionMapper practiceSessionMapper;
    private final InterviewSessionMapper interviewSessionMapper;
    private final WrongQuestionMapper wrongQuestionMapper;
    private final LearningFootprintMapper footprintMapper;
    private final SubjectMapper subjectMapper;
    private final StageMapper stageMapper;
    private final CourseMapper courseMapper;
    private final QuestionMapper questionMapper;
    private final StudentPracticedQuestionMapper practicedQuestionMapper;
    private final OperationLogService operationLogService;

    public PageResult<StudentAdminSummaryVO> list(String keyword, String status, long page, long pageSize) {
        LambdaQueryWrapper<Student> wrapper = studentWrapper(keyword, status);
        Page<Student> result = studentMapper.selectPage(new Page<>(page, pageSize), wrapper);
        return PageResult.from(result, this::toSummary);
    }

    public StudentDetailVO detail(Long studentId) {
        Student student = studentMapper.selectById(studentId);
        if (student == null) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        StudentStatsVO stats = new StudentStatsVO(
                nz(learningEventMapper.countLearningDaysByStudent(studentId)),
                nz(courseLearningRecordMapper.countLearnedByStudent(studentId)),
                nz(practicedQuestionMapper.countByStudent(studentId)),
                nz(interviewSessionMapper.countCompletedByStudent(studentId)),
                nz(wrongQuestionMapper.countPendingByStudent(studentId))
        );

        List<PracticeSession> practices = practiceSessionMapper.selectList(
                new LambdaQueryWrapper<PracticeSession>()
                        .eq(PracticeSession::getStudentId, studentId)
                        .orderByDesc(PracticeSession::getCompletedAt)
                        .last("LIMIT 5"));
        Map<Long, String> subjectNames = subjectNames(practices.stream()
                .map(PracticeSession::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, String> stageNames = stageNames(practices.stream()
                .map(PracticeSession::getStageId).filter(Objects::nonNull).collect(Collectors.toSet()));

        List<StudentPracticedQuestion> practiced = practicedQuestionMapper.selectList(
                new LambdaQueryWrapper<StudentPracticedQuestion>()
                        .eq(StudentPracticedQuestion::getStudentId, studentId)
                        .orderByDesc(StudentPracticedQuestion::getLastPracticedAt)
                        .last("LIMIT 5"));
        Set<Long> practicedQuestionIds = practiced.stream().map(StudentPracticedQuestion::getQuestionId)
                .collect(Collectors.toSet());
        Map<Long, Question> practicedQuestions = practicedQuestionIds.isEmpty() ? Map.of()
                : questionMapper.selectBatchIds(practicedQuestionIds).stream()
                        .collect(Collectors.toMap(Question::getId, Function.identity()));
        Set<Long> practicedStageIds = practicedQuestions.values().stream().map(Question::getStageId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Stage> practicedStages = practicedStageIds.isEmpty() ? Map.of()
                : stageMapper.selectBatchIds(practicedStageIds).stream()
                        .collect(Collectors.toMap(Stage::getId, Function.identity()));
        Map<Long, String> practicedSubjectNames = subjectNames(practicedStages.values().stream()
                .map(Stage::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));

        List<InterviewSession> interviews = interviewSessionMapper.selectList(
                new LambdaQueryWrapper<InterviewSession>()
                        .eq(InterviewSession::getStudentId, studentId)
                        .orderByDesc(InterviewSession::getStartedAt)
                        .last("LIMIT 5"));
        Map<Long, String> interviewSubjectNames = subjectNames(interviews.stream()
                .map(InterviewSession::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));

        List<LearningFootprint> footprints = footprintMapper.selectList(
                new LambdaQueryWrapper<LearningFootprint>()
                        .eq(LearningFootprint::getStudentId, studentId)
                        .orderByDesc(LearningFootprint::getClickedAt)
                        .last("LIMIT 5"));
        Set<Long> courseIds = footprints.stream().map(LearningFootprint::getCourseId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Course> courseMap = courseIds.isEmpty() ? Map.of()
                : courseMapper.selectBatchIds(courseIds).stream()
                        .collect(Collectors.toMap(Course::getId, Function.identity()));
        Map<Long, String> footprintSubjectNames = subjectNames(courseMap.values().stream()
                .map(Course::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));

        return new StudentDetailVO(
                toInfo(student),
                stats,
                practices.stream().map(p -> toPracticeBrief(p, subjectNames, stageNames)).toList(),
                practiced.stream().map(record -> {
                    Question question = practicedQuestions.get(record.getQuestionId());
                    Stage stage = question == null ? null : practicedStages.get(question.getStageId());
                    return toPracticedQuestionBrief(record, question, stage,
                            stage == null ? null : practicedSubjectNames.get(stage.getSubjectId()));
                }).toList(),
                interviews.stream().map(i -> toInterviewBrief(i, interviewSubjectNames)).toList(),
                footprints.stream().map(f -> {
                    Course course = courseMap.get(f.getCourseId());
                    return new FootprintBriefVO(
                            String.valueOf(f.getId()),
                            f.getCourseId() == null ? null : String.valueOf(f.getCourseId()),
                            course == null ? null : course.getTitle(),
                            course == null || course.getSubjectId() == null ? null : String.valueOf(course.getSubjectId()),
                            course == null ? null : footprintSubjectNames.get(course.getSubjectId()),
                            toInstant(f.getClickedAt()),
                            course != null && course.getDeletedAt() != null);
                }).toList()
        );
    }

    public PageResult<FootprintBriefVO> listFootprints(Long studentId, long page, long pageSize) {
        requireStudent(studentId);
        Page<LearningFootprint> result = footprintMapper.selectPage(new Page<>(page, pageSize),
                new LambdaQueryWrapper<LearningFootprint>()
                        .eq(LearningFootprint::getStudentId, studentId)
                        .orderByDesc(LearningFootprint::getClickedAt));
        Set<Long> courseIds = result.getRecords().stream().map(LearningFootprint::getCourseId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Course> courses = courseIds.isEmpty() ? Map.of()
                : courseMapper.selectBatchIds(courseIds).stream()
                        .collect(Collectors.toMap(Course::getId, Function.identity()));
        Map<Long, String> subjects = subjectNames(courses.values().stream()
                .map(Course::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));
        return PageResult.from(result, footprint -> {
            Course course = courses.get(footprint.getCourseId());
            return new FootprintBriefVO(
                    String.valueOf(footprint.getId()),
                    idString(footprint.getCourseId()),
                    course == null ? null : course.getTitle(),
                    course == null ? null : idString(course.getSubjectId()),
                    course == null ? null : subjects.get(course.getSubjectId()),
                    toInstant(footprint.getClickedAt()),
                    course != null && course.getDeletedAt() != null);
        });
    }

    public PageResult<PracticeSessionBriefVO> listPracticeSessions(Long studentId, Long subjectId,
                                                                   String dateFrom, String dateTo,
                                                                   long page, long pageSize) {
        requireStudent(studentId);
        LambdaQueryWrapper<PracticeSession> wrapper = new LambdaQueryWrapper<PracticeSession>()
                .eq(PracticeSession::getStudentId, studentId);
        if (subjectId != null) {
            wrapper.eq(PracticeSession::getSubjectId, subjectId);
        }
        LocalDateTime from = parseDateStart(dateFrom, "date_from");
        LocalDateTime to = parseDateEnd(dateTo, "date_to");
        if (from != null) {
            wrapper.ge(PracticeSession::getCompletedAt, from);
        }
        if (to != null) {
            wrapper.lt(PracticeSession::getCompletedAt, to);
        }
        wrapper.orderByDesc(PracticeSession::getCompletedAt);
        Page<PracticeSession> result = practiceSessionMapper.selectPage(new Page<>(page, pageSize), wrapper);
        Map<Long, String> subjects = subjectNames(result.getRecords().stream()
                .map(PracticeSession::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, String> stages = stageNames(result.getRecords().stream()
                .map(PracticeSession::getStageId).filter(Objects::nonNull).collect(Collectors.toSet()));
        return PageResult.from(result, session -> toPracticeBrief(session, subjects, stages));
    }

    public PageResult<InterviewSessionBriefVO> listInterviewSessions(Long studentId, Long subjectId,
                                                                     String status, String dateFrom, String dateTo,
                                                                     long page, long pageSize) {
        requireStudent(studentId);
        LambdaQueryWrapper<InterviewSession> wrapper = new LambdaQueryWrapper<InterviewSession>()
                .eq(InterviewSession::getStudentId, studentId);
        if (subjectId != null) {
            wrapper.eq(InterviewSession::getSubjectId, subjectId);
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(InterviewSession::getStatus, status.trim());
        }
        LocalDateTime from = parseDateStart(dateFrom, "date_from");
        LocalDateTime to = parseDateEnd(dateTo, "date_to");
        if (from != null) {
            wrapper.ge(InterviewSession::getStartedAt, from);
        }
        if (to != null) {
            wrapper.lt(InterviewSession::getStartedAt, to);
        }
        wrapper.orderByDesc(InterviewSession::getStartedAt);
        Page<InterviewSession> result = interviewSessionMapper.selectPage(new Page<>(page, pageSize), wrapper);
        Map<Long, String> subjects = subjectNames(result.getRecords().stream()
                .map(InterviewSession::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));
        return PageResult.from(result, session -> toInterviewBrief(session, subjects));
    }

    public PageResult<PracticedQuestionBriefVO> listPracticedQuestions(Long studentId, long page, long pageSize) {
        requireStudent(studentId);
        Page<StudentPracticedQuestion> result = practicedQuestionMapper.selectPage(
                new Page<>(page, pageSize),
                new LambdaQueryWrapper<StudentPracticedQuestion>()
                        .eq(StudentPracticedQuestion::getStudentId, studentId)
                        .orderByDesc(StudentPracticedQuestion::getLastPracticedAt));
        Set<Long> questionIds = result.getRecords().stream().map(StudentPracticedQuestion::getQuestionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Question> questions = questionIds.isEmpty() ? Map.of()
                : questionMapper.selectBatchIds(questionIds).stream()
                        .collect(Collectors.toMap(Question::getId, Function.identity()));
        Set<Long> stageIds = questions.values().stream().map(Question::getStageId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Stage> stages = stageIds.isEmpty() ? Map.of()
                : stageMapper.selectBatchIds(stageIds).stream()
                        .collect(Collectors.toMap(Stage::getId, Function.identity()));
        Map<Long, String> subjects = subjectNames(stages.values().stream()
                .map(Stage::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));
        return PageResult.from(result, record -> {
            Question question = questions.get(record.getQuestionId());
            Stage stage = question == null ? null : stages.get(question.getStageId());
            return toPracticedQuestionBrief(record, question, stage,
                    stage == null ? null : subjects.get(stage.getSubjectId()));
        });
    }

    private Student requireStudent(Long studentId) {
        Student student = studentMapper.selectById(studentId);
        if (student == null) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        return student;
    }

    private static LocalDateTime parseDateStart(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim()).atStartOfDay();
        } catch (Exception e) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, field + " 格式应为 YYYY-MM-DD");
        }
    }

    private static LocalDateTime parseDateEnd(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim()).plusDays(1).atStartOfDay();
        } catch (Exception e) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, field + " 格式应为 YYYY-MM-DD");
        }
    }

    @Transactional
    public StudentAdminSummaryVO updateStatus(Long studentId, StudentStatusRequest request,
                                              HttpServletRequest servletRequest) {
        Student student = studentMapper.selectById(studentId);
        if (student == null) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        String target = request.getStatus() == null ? "" : request.getStatus().trim();
        if (!"active".equals(target) && !"disabled".equals(target)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "状态只能为 active 或 disabled");
        }
        if ("cancelling".equals(student.getStatus())) {
            throw new BizException(ErrorCode.STUDENT_STATUS_CONFLICT, "注销中的学员不可由后台修改状态");
        }
        String before = student.getStatus();
        if (target.equals(before)) {
            return toSummary(student);
        }
        if ("disabled".equals(target)) {
            student.setDisabledAt(LocalDateTime.now(ZoneOffset.UTC));
            student.setDisabledReason(request.getDisabledReason());
        } else {
            student.setDisabledAt(null);
            student.setDisabledReason(null);
        }
        student.setStatus(target);
        studentMapper.updateById(student);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("student_id", String.valueOf(studentId));
        detail.put("before", before);
        detail.put("after", target);
        if (request.getDisabledReason() != null) {
            detail.put("disabled_reason", request.getDisabledReason());
        }
        operationLogService.record("student.status", "student", String.valueOf(studentId),
                "success", detail, servletRequest);
        return toSummary(student);
    }

    private LambdaQueryWrapper<Student> studentWrapper(String keyword, String status) {
        LambdaQueryWrapper<Student> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            wrapper.eq(Student::getStatus, status.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            wrapper.and(w -> w.like(Student::getNickname, value).or().like(Student::getPhone, value));
        }
        wrapper.orderByDesc(Student::getCreatedAt);
        return wrapper;
    }

    private StudentAdminSummaryVO toSummary(Student student) {
        Long id = student.getId();
        return new StudentAdminSummaryVO(
                String.valueOf(id),
                maskPhone(student.getPhone()),
                student.getNickname(),
                student.getStatus(),
                toInstant(student.getCreatedAt()),
                toInstant(student.getLastLoginAt()),
                nz(learningEventMapper.countLearningDaysByStudent(id)),
                nz(practicedQuestionMapper.countByStudent(id)),
                nz(interviewSessionMapper.countCompletedByStudent(id))
        );
    }

    private StudentInfoVO toInfo(Student student) {
        return new StudentInfoVO(
                String.valueOf(student.getId()),
                maskPhone(student.getPhone()),
                student.getNickname(),
                student.getStatus(),
                student.getRecordingConsentStatus(),
                toInstant(student.getCreatedAt()),
                toInstant(student.getLastLoginAt()),
                toInstant(student.getDisabledAt()),
                student.getDisabledReason(),
                toInstant(student.getCancelRequestedAt()),
                toInstant(student.getCancelEffectiveAt())
        );
    }

    private PracticedQuestionBriefVO toPracticedQuestionBrief(StudentPracticedQuestion record,
                                                              Question question, Stage stage,
                                                              String subjectName) {
        return new PracticedQuestionBriefVO(
                idString(record.getQuestionId()),
                question == null ? null : question.getQuestionType(),
                question == null ? null : question.getStem(),
                stage == null ? null : idString(stage.getSubjectId()),
                subjectName,
                stage == null ? null : idString(stage.getId()),
                stage == null ? null : stage.getName(),
                record.getPracticeCount() == null ? 0 : record.getPracticeCount(),
                record.getLastIsCorrect() == null ? null : Integer.valueOf(1).equals(record.getLastIsCorrect()),
                toInstant(record.getLastPracticedAt())
        );
    }

    private PracticeSessionBriefVO toPracticeBrief(PracticeSession session, Map<Long, String> subjectNames,
                                                   Map<Long, String> stageNames) {
        return new PracticeSessionBriefVO(
                String.valueOf(session.getId()),
                idString(session.getSubjectId()),
                subjectNames.get(session.getSubjectId()),
                idString(session.getStageId()),
                stageNames.get(session.getStageId()),
                session.getTotalQuestions(),
                session.getAnsweredCount(),
                session.getCorrectCount(),
                session.getWrongCount(),
                session.getScore(),
                session.getMaxScore(),
                toInstant(session.getCompletedAt())
        );
    }

    private InterviewSessionBriefVO toInterviewBrief(InterviewSession session, Map<Long, String> subjectNames) {
        return new InterviewSessionBriefVO(
                String.valueOf(session.getId()),
                idString(session.getSubjectId()),
                subjectNames.get(session.getSubjectId()),
                session.getDifficulty(),
                session.getQuestionCount(),
                session.getStatus(),
                session.getTotalScore(),
                toInstant(session.getStartedAt()),
                toInstant(session.getEndedAt())
        );
    }

    private Map<Long, String> subjectNames(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return subjectMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Subject::getId, Subject::getName));
    }

    private Map<Long, String> stageNames(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return stageMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Stage::getId, Stage::getName));
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private static String idString(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static long nz(Long value) {
        return value == null ? 0L : value;
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
