package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.InterviewSession;
import com.yunshu.zhixue.module.admin.entity.StudentLearningEvent;
import com.yunshu.zhixue.module.admin.entity.StudentMessage;
import com.yunshu.zhixue.module.admin.mapper.InterviewSessionMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentLearningEventMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentMessageMapper;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.InterviewQuestion;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.module.student.dto.InterviewAnswerRequest;
import com.yunshu.zhixue.module.student.dto.InterviewStartRequest;
import com.yunshu.zhixue.module.student.entity.InterviewReport;
import com.yunshu.zhixue.module.student.entity.InterviewReportDimension;
import com.yunshu.zhixue.module.student.entity.InterviewSessionQuestion;
import com.yunshu.zhixue.module.student.entity.StudentAccount;
import com.yunshu.zhixue.module.student.mapper.InterviewReportDimensionMapper;
import com.yunshu.zhixue.module.student.mapper.InterviewReportMapper;
import com.yunshu.zhixue.module.student.mapper.InterviewSessionQuestionMapper;
import com.yunshu.zhixue.module.student.mapper.StudentAccountMapper;
import com.yunshu.zhixue.module.student.vo.InterviewAnswerVO;
import com.yunshu.zhixue.module.student.vo.InterviewConfigVO;
import com.yunshu.zhixue.module.student.vo.InterviewFinishVO;
import com.yunshu.zhixue.module.student.vo.InterviewHistoryComparisonVO;
import com.yunshu.zhixue.module.student.vo.InterviewQuestionVO;
import com.yunshu.zhixue.module.student.vo.InterviewQuotaVO;
import com.yunshu.zhixue.module.student.vo.InterviewReportDimensionVO;
import com.yunshu.zhixue.module.student.vo.InterviewReportQuestionVO;
import com.yunshu.zhixue.module.student.vo.InterviewReportSummaryVO;
import com.yunshu.zhixue.module.student.vo.InterviewReportVO;
import com.yunshu.zhixue.module.student.vo.InterviewSessionDetailVO;
import com.yunshu.zhixue.module.student.vo.InterviewSessionSummaryVO;
import com.yunshu.zhixue.module.student.vo.InterviewSessionVO;
import com.yunshu.zhixue.module.student.vo.InterviewStartVO;
import com.yunshu.zhixue.module.student.vo.InterviewSubjectOptionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学员端 AI 面试（C07 精简版）：配置、开始、作答、结束与结果报告。
 *
 * <p>当前为纯文本作答，评分使用本地模拟（参考答案覆盖度），不接入语音/录音与大模型。</p>
 */
@Service
@RequiredArgsConstructor
public class InterviewService {

    private static final int DAILY_LIMIT = 5;
    private static final List<Integer> QUESTION_COUNTS = List.of(3, 5, 8, 10, 15);
    private static final Set<Integer> ALLOWED_COUNTS = Set.copyOf(QUESTION_COUNTS);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final SubjectMapper subjectMapper;
    private final InterviewQuestionMapper interviewQuestionMapper;
    private final AbilityDimensionMapper dimensionMapper;
    private final InterviewSessionMapper sessionMapper;
    private final InterviewSessionQuestionMapper sessionQuestionMapper;
    private final InterviewReportMapper reportMapper;
    private final InterviewReportDimensionMapper reportDimensionMapper;
    private final StudentAccountMapper studentAccountMapper;
    private final StudentLearningEventMapper learningEventMapper;
    private final StudentMessageMapper studentMessageMapper;

    public InterviewConfigVO config(Long studentId) {
        List<InterviewSubjectOptionVO> subjects = subjectMapper.selectList(
                        new LambdaQueryWrapper<Subject>().orderByAsc(Subject::getSortOrder))
                .stream()
                .map(subject -> {
                    long count = nz(interviewQuestionMapper.countPublishedBySubject(subject.getId()));
                    return new InterviewSubjectOptionVO(
                            String.valueOf(subject.getId()),
                            subject.getName(),
                            subject.getDescription(),
                            count,
                            interviewQuestionMapper.listPublishedDifficultiesBySubject(subject.getId())
                    );
                })
                .filter(item -> item.publishedQuestionCount() > 0)
                .toList();
        StudentAccount student = studentAccountMapper.selectById(studentId);
        return new InterviewConfigVO(
                subjects,
                interviewQuestionMapper.listPublishedDifficulties(),
                QUESTION_COUNTS,
                quota(studentId),
                student == null ? null : student.getRecordingConsentStatus()
        );
    }

    @Transactional
    public InterviewStartVO start(Long studentId, InterviewStartRequest request) {
        String clientKey = request.getClientSessionKey() == null ? "" : request.getClientSessionKey().trim();
        if (clientKey.isEmpty() || clientKey.length() > 64) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "client_session_key 不合法");
        }
        if (!ALLOWED_COUNTS.contains(request.getQuestionCount())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "题量只能为 3/5/8/10/15");
        }
        String difficulty = normalizeDifficulty(request.getDifficulty());
        Subject subject = subjectMapper.selectById(request.getSubjectId());
        if (subject == null) {
            throw new BizException(ErrorCode.SUBJECT_NOT_FOUND);
        }

        InterviewSession existing = sessionMapper.selectOne(new LambdaQueryWrapper<InterviewSession>()
                .eq(InterviewSession::getClientSessionKey, clientKey));
        if (existing != null) {
            if (!Objects.equals(existing.getStudentId(), studentId)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "client_session_key 已被占用");
            }
            List<InterviewSessionQuestion> questions = sessionQuestions(existing.getId());
            return new InterviewStartVO(toSessionVO(existing, subject), toQuestionVOs(questions),
                    quota(studentId), true);
        }

        InterviewQuotaVO currentQuota = quota(studentId);
        if (currentQuota.remaining() <= 0) {
            throw new BizException(ErrorCode.INTERVIEW_DAILY_QUOTA_EXHAUSTED);
        }
        boolean recordingConsent = Boolean.TRUE.equals(request.getRecordingConsent());
        if (recordingConsent) {
            StudentAccount student = studentAccountMapper.selectById(studentId);
            if (student == null || !"allowed".equals(student.getRecordingConsentStatus())) {
                throw new BizException(ErrorCode.RECORDING_CONSENT_WITHDRAWN);
            }
        }

        List<InterviewQuestion> pool = interviewQuestionMapper.selectList(
                new LambdaQueryWrapper<InterviewQuestion>()
                        .eq(InterviewQuestion::getSubjectId, subject.getId())
                        .eq(InterviewQuestion::getDifficulty, difficulty)
                        .eq(InterviewQuestion::getStatus, "published"));
        if (pool.size() < request.getQuestionCount()) {
            throw new BizException(ErrorCode.NO_INTERVIEW_QUESTIONS_AVAILABLE);
        }
        List<InterviewQuestion> selected = selectQuestions(pool, request.getQuestionCount());

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        InterviewSession session = new InterviewSession();
        session.setStudentId(studentId);
        session.setClientSessionKey(clientKey);
        session.setSubjectId(subject.getId());
        session.setDifficulty(difficulty);
        session.setQuestionCount(request.getQuestionCount());
        session.setRecordingConsent(recordingConsent ? 1 : 0);
        session.setRecordingConsentAt(recordingConsent ? now : null);
        session.setStatus("in_progress");
        session.setQuotaDate(LocalDate.now(BUSINESS_ZONE));
        session.setStartedAt(now);
        session.setExpiresAt(now.plusDays(7));
        session.setCreatedAt(now);
        session.setUpdatedAt(now);
        sessionMapper.insert(session);

        List<InterviewSessionQuestion> sessionQuestions = new ArrayList<>();
        for (int i = 0; i < selected.size(); i++) {
            InterviewQuestion question = selected.get(i);
            InterviewSessionQuestion row = new InterviewSessionQuestion();
            row.setInterviewSessionId(session.getId());
            row.setInterviewQuestionId(question.getId());
            row.setDimensionId(question.getDimensionId());
            row.setQuestionOrder(i + 1);
            row.setStemSnapshot(question.getStem());
            row.setReferencePointsSnapshot(question.getReferencePoints());
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            sessionQuestionMapper.insert(row);
            sessionQuestions.add(row);
        }
        return new InterviewStartVO(toSessionVO(session, subject), toQuestionVOs(sessionQuestions),
                quota(studentId), false);
    }

    public InterviewSessionDetailVO sessionDetail(Long studentId, Long sessionId) {
        InterviewSession session = requireSession(studentId, sessionId);
        List<InterviewSessionQuestion> questions = sessionQuestions(sessionId);
        boolean expired = "in_progress".equals(session.getStatus())
                && session.getExpiresAt() != null
                && session.getExpiresAt().isBefore(LocalDateTime.now(ZoneOffset.UTC));
        if (expired) {
            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            sessionMapper.update(null, new UpdateWrapper<InterviewSession>()
                    .eq("id", sessionId)
                    .set("status", "voided")
                    .set("ended_at", now));
            session.setStatus("voided");
            session.setEndedAt(now);
        }
        InterviewReportVO report = "completed".equals(session.getStatus())
                ? buildReport(findReportBySession(sessionId)) : null;
        return new InterviewSessionDetailVO(toSessionVO(session), toQuestionVOs(questions),
                quota(studentId), expired, report);
    }

    @Transactional(noRollbackFor = BizException.class)
    public InterviewAnswerVO answer(Long studentId, Long sessionId, InterviewAnswerRequest request) {
        InterviewSession session = requireSession(studentId, sessionId);
        if (!"in_progress".equals(session.getStatus())) {
            throw new BizException(ErrorCode.INTERVIEW_SESSION_NOT_IN_PROGRESS);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (session.getExpiresAt() != null && session.getExpiresAt().isBefore(now)) {
            sessionMapper.update(null, new UpdateWrapper<InterviewSession>()
                    .eq("id", sessionId)
                    .set("status", "voided")
                    .set("ended_at", now));
            throw new BizException(ErrorCode.INTERVIEW_SESSION_EXPIRED);
        }
        InterviewSessionQuestion question = sessionQuestionMapper.selectOne(
                new LambdaQueryWrapper<InterviewSessionQuestion>()
                        .eq(InterviewSessionQuestion::getInterviewSessionId, sessionId)
                        .eq(InterviewSessionQuestion::getInterviewQuestionId, request.getInterviewQuestionId()));
        if (question == null) {
            throw new BizException(ErrorCode.INTERVIEW_QUESTION_NOT_IN_SESSION);
        }
        if (question.getAnsweredAt() != null) {
            throw new BizException(ErrorCode.INTERVIEW_QUESTION_ALREADY_ANSWERED);
        }
        String answerSource = request.getAnswerSource() == null ? "text" : request.getAnswerSource().trim();
        if (!"text".equals(answerSource)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "当前仅支持文本作答");
        }
        String answer = request.getAnswer() == null ? "" : request.getAnswer().trim();
        if (answer.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请输入回答");
        }
        double similarity = similarity(question.getReferencePointsSnapshot(), answer);
        BigDecimal score = BigDecimal.valueOf(Math.min(10, Math.round(similarity * 100) / 10.0))
                .setScale(1, RoundingMode.HALF_UP);
        String comment = String.format(
                "本地模拟评分：根据参考要点覆盖度估算 %s / 10 分（覆盖度约 %d%%）。当前未接入大模型，后续接入后将提供更细致的面试点评。",
                score.stripTrailingZeros().toPlainString(),
                Math.round(similarity * 100));

        sessionQuestionMapper.update(null, new UpdateWrapper<InterviewSessionQuestion>()
                .eq("id", question.getId())
                .set("student_answer", answer)
                .set("answer_source", answerSource)
                .set("score", score)
                .set("ai_comment", comment)
                .set("answered_at", now)
                .set("graded_at", now));
        return new InterviewAnswerVO(
                String.valueOf(question.getInterviewQuestionId()),
                score,
                comment,
                toInstant(now),
                toInstant(now),
                quota(studentId)
        );
    }

    @Transactional(noRollbackFor = BizException.class)
    public InterviewFinishVO finish(Long studentId, Long sessionId) {
        InterviewSession session = requireSession(studentId, sessionId);
        if ("completed".equals(session.getStatus())) {
            InterviewReport report = findReportBySession(sessionId);
            return new InterviewFinishVO(toSessionVO(session),
                    report == null ? null : buildReport(report), "本场面试已完成");
        }
        if (!"in_progress".equals(session.getStatus())) {
            throw new BizException(ErrorCode.INTERVIEW_SESSION_NOT_IN_PROGRESS);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (session.getExpiresAt() != null && session.getExpiresAt().isBefore(now)) {
            sessionMapper.update(null, new UpdateWrapper<InterviewSession>()
                    .eq("id", sessionId)
                    .set("status", "voided")
                    .set("ended_at", now));
            throw new BizException(ErrorCode.INTERVIEW_SESSION_EXPIRED);
        }
        List<InterviewSessionQuestion> questions = sessionQuestions(sessionId);
        List<InterviewSessionQuestion> answered = questions.stream()
                .filter(question -> question.getAnsweredAt() != null && question.getScore() != null)
                .toList();
        if (answered.isEmpty()) {
            sessionMapper.update(null, new UpdateWrapper<InterviewSession>()
                    .eq("id", sessionId)
                    .set("status", "voided")
                    .set("ended_at", now));
            return new InterviewFinishVO(toSessionVO(requireSession(studentId, sessionId)),
                    null, "本场面试未作答，已作废，不生成报告");
        }

        InterviewReport report = generateReport(session, answered, now);
        InterviewSession updated = requireSession(studentId, sessionId);
        return new InterviewFinishVO(toSessionVO(updated), buildReport(report), "面试报告已生成");
    }

    public InterviewReportVO report(Long studentId, Long reportId) {
        InterviewReport report = reportMapper.selectById(reportId);
        if (report == null || !Objects.equals(report.getStudentId(), studentId)) {
            throw new BizException(ErrorCode.INTERVIEW_REPORT_NOT_FOUND);
        }
        return buildReport(report);
    }

    public PageResult<InterviewSessionSummaryVO> history(Long studentId, String status, Long subjectId,
                                                         String dateFrom, String dateTo,
                                                         long page, long pageSize) {
        LambdaQueryWrapper<InterviewSession> wrapper = new LambdaQueryWrapper<InterviewSession>()
                .eq(InterviewSession::getStudentId, studentId);
        if (hasText(status)) {
            wrapper.eq(InterviewSession::getStatus, status.trim());
        }
        if (subjectId != null) {
            wrapper.eq(InterviewSession::getSubjectId, subjectId);
        }
        LocalDateTime from = parseDateStart(dateFrom);
        LocalDateTime to = parseDateEnd(dateTo);
        if (from != null) {
            wrapper.ge(InterviewSession::getStartedAt, from);
        }
        if (to != null) {
            wrapper.lt(InterviewSession::getStartedAt, to);
        }
        wrapper.orderByDesc(InterviewSession::getStartedAt);
        Page<InterviewSession> result = sessionMapper.selectPage(new Page<>(page, pageSize), wrapper);
        Map<Long, Subject> subjects = subjects(result.getRecords().stream()
                .map(InterviewSession::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Set<Long> sessionIds = result.getRecords().stream().map(InterviewSession::getId)
                .collect(Collectors.toSet());
        Map<Long, InterviewReport> reports = sessionIds.isEmpty() ? Map.of()
                : reportMapper.selectList(new LambdaQueryWrapper<InterviewReport>()
                        .in(InterviewReport::getInterviewSessionId, sessionIds))
                .stream()
                .collect(Collectors.toMap(InterviewReport::getInterviewSessionId, Function.identity(), (a, b) -> a));
        return PageResult.from(result, session -> {
            Subject subject = subjects.get(session.getSubjectId());
            InterviewReport report = reports.get(session.getId());
            return new InterviewSessionSummaryVO(
                    String.valueOf(session.getId()),
                    idString(session.getSubjectId()),
                    subject == null ? null : subject.getName(),
                    session.getDifficulty(),
                    session.getQuestionCount() == null ? 0 : session.getQuestionCount(),
                    session.getStatus(),
                    session.getTotalScore(),
                    toInstant(session.getStartedAt()),
                    toInstant(session.getEndedAt()),
                    report == null ? null : String.valueOf(report.getId())
            );
        });
    }

    private InterviewReport generateReport(InterviewSession session, List<InterviewSessionQuestion> answered,
                                           LocalDateTime now) {
        InterviewReport existing = findReportBySession(session.getId());
        if (existing != null) {
            return existing;
        }
        Map<Long, List<InterviewSessionQuestion>> byDimension = answered.stream()
                .collect(Collectors.groupingBy(InterviewSessionQuestion::getDimensionId));
        List<InterviewReportDimension> dimensionRows = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int dimensionCount = 0;
        for (Map.Entry<Long, List<InterviewSessionQuestion>> entry : byDimension.entrySet()) {
            BigDecimal sum = entry.getValue().stream()
                    .map(InterviewSessionQuestion::getScore)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            int count = entry.getValue().size();
            if (count == 0) continue;
            BigDecimal score = sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.TEN).setScale(2, RoundingMode.HALF_UP);
            InterviewReportDimension row = new InterviewReportDimension();
            row.setDimensionId(entry.getKey());
            row.setScore(score);
            row.setQuestionCount(count);
            row.setCreatedAt(now);
            dimensionRows.add(row);
            total = total.add(score);
            dimensionCount++;
        }
        BigDecimal totalScore = dimensionCount == 0 ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(dimensionCount), 2, RoundingMode.HALF_UP);
        Map<Long, AbilityDimension> dimensions = dimensions(dimensionRows.stream()
                .map(InterviewReportDimension::getDimensionId).collect(Collectors.toSet()));
        List<InterviewReportDimension> sorted = dimensionRows.stream()
                .sorted(Comparator.comparing(InterviewReportDimension::getScore).reversed())
                .toList();
        String topName = dimensionName(dimensions, sorted.get(0).getDimensionId());
        String lowName = dimensionName(dimensions, sorted.get(sorted.size() - 1).getDimensionId());
        BigDecimal topScore = sorted.get(0).getScore();
        BigDecimal lowScore = sorted.get(sorted.size() - 1).getScore();
        String strengths = sorted.size() >= 2
                ? String.format("「%s」维度表现较好（%s 分）。", topName, scoreText(topScore))
                : String.format("本次面试在「%s」维度有有效作答（%s 分）。", topName, scoreText(topScore));
        String weaknesses = sorted.size() >= 2
                ? String.format("「%s」维度相对薄弱（%s 分）。", lowName, scoreText(lowScore))
                : "本次仅考察 1 个维度，建议下次增加题量以覆盖更多能力维度。";
        String improvement = String.format("建议围绕「%s」维度补充知识，并结合真实项目案例进行针对性练习。", lowName);
        String ability = String.format("继续通过刷题与 AI 面试训练提升「%s」维度。", lowName);

        InterviewReport report = new InterviewReport();
        report.setInterviewSessionId(session.getId());
        report.setStudentId(session.getStudentId());
        report.setSubjectId(session.getSubjectId());
        report.setDifficulty(session.getDifficulty());
        report.setTotalScore(totalScore);
        report.setDimensionCount(dimensionCount);
        report.setStrengths(strengths);
        report.setWeaknesses(weaknesses);
        report.setImprovementSuggestions(improvement);
        report.setAbilitySuggestions(ability);
        report.setGeneratedAt(now);
        report.setCreatedAt(now);
        report.setUpdatedAt(now);
        reportMapper.insert(report);
        for (InterviewReportDimension row : dimensionRows) {
            row.setReportId(report.getId());
            reportDimensionMapper.insert(row);
        }
        sessionMapper.update(null, new UpdateWrapper<InterviewSession>()
                .eq("id", session.getId())
                .set("status", "completed")
                .set("ended_at", now)
                .set("total_score", totalScore));

        StudentLearningEvent event = new StudentLearningEvent();
        event.setStudentId(session.getStudentId());
        event.setEventType("interview_completed");
        event.setRelatedId(session.getId());
        event.setOccurredAt(now);
        learningEventMapper.insert(event);

        StudentMessage message = new StudentMessage();
        message.setStudentId(session.getStudentId());
        message.setMessageType("interview_report");
        message.setTitle("面试报告已生成");
        message.setContent("你的 AI 面试已完成，总分 " + scoreText(totalScore) + " 分，可前往面试记录查看报告。");
        message.setRelatedType("interview_report");
        message.setRelatedId(report.getId());
        message.setIsRead(0);
        message.setCreatedAt(now);
        message.setUpdatedAt(now);
        studentMessageMapper.insert(message);
        return report;
    }

    private InterviewReportVO buildReport(InterviewReport report) {
        if (report == null) {
            return null;
        }
        Subject subject = subjectMapper.selectById(report.getSubjectId());
        List<AbilityDimension> allDimensions = dimensionMapper.selectList(
                new LambdaQueryWrapper<AbilityDimension>().orderByAsc(AbilityDimension::getSortOrder));
        Map<Long, InterviewReportDimension> scores = reportDimensionMapper.selectList(
                        new LambdaQueryWrapper<InterviewReportDimension>()
                                .eq(InterviewReportDimension::getReportId, report.getId()))
                .stream()
                .collect(Collectors.toMap(InterviewReportDimension::getDimensionId, Function.identity(), (a, b) -> a));
        List<InterviewReportDimensionVO> dimensions = allDimensions.stream()
                .map(dimension -> new InterviewReportDimensionVO(
                        String.valueOf(dimension.getId()),
                        dimension.getCode(),
                        dimension.getName(),
                        dimension.getColor(),
                        scores.containsKey(dimension.getId()) ? scores.get(dimension.getId()).getScore() : null,
                        scores.containsKey(dimension.getId()) ? scores.get(dimension.getId()).getQuestionCount() : 0,
                        scores.containsKey(dimension.getId())
                ))
                .toList();
        Map<Long, AbilityDimension> dimensionMap = allDimensions.stream()
                .collect(Collectors.toMap(AbilityDimension::getId, Function.identity()));
        InterviewHistoryComparisonVO historyComparison = buildHistoryComparison(report, scores);
        List<InterviewReportQuestionVO> questions = sessionQuestions(report.getInterviewSessionId()).stream()
                .map(question -> new InterviewReportQuestionVO(
                        String.valueOf(question.getInterviewQuestionId()),
                        question.getQuestionOrder() == null ? 0 : question.getQuestionOrder(),
                        question.getStemSnapshot(),
                        question.getStudentAnswer(),
                        question.getScore(),
                        question.getAiComment(),
                        idString(question.getDimensionId()),
                        dimensionName(dimensionMap, question.getDimensionId()),
                        toInstant(question.getAnsweredAt())
                ))
                .toList();
        return new InterviewReportVO(
                String.valueOf(report.getId()),
                String.valueOf(report.getInterviewSessionId()),
                idString(report.getSubjectId()),
                subject == null ? null : subject.getName(),
                report.getDifficulty(),
                report.getTotalScore(),
                report.getDimensionCount() == null ? 0 : report.getDimensionCount(),
                dimensions,
                questions,
                report.getStrengths(),
                report.getWeaknesses(),
                report.getImprovementSuggestions(),
                report.getAbilitySuggestions(),
                toInstant(report.getGeneratedAt()),
                historyComparison
        );
    }

    private InterviewHistoryComparisonVO buildHistoryComparison(
            InterviewReport report, Map<Long, InterviewReportDimension> currentScores) {
        if (report.getGeneratedAt() == null) {
            return null;
        }
        InterviewReport previous = reportMapper.selectOne(new LambdaQueryWrapper<InterviewReport>()
                .eq(InterviewReport::getStudentId, report.getStudentId())
                .eq(InterviewReport::getSubjectId, report.getSubjectId())
                .eq(InterviewReport::getDifficulty, report.getDifficulty())
                .ne(InterviewReport::getId, report.getId())
                .lt(InterviewReport::getGeneratedAt, report.getGeneratedAt())
                .orderByDesc(InterviewReport::getGeneratedAt)
                .last("LIMIT 1"));
        if (previous == null) {
            return null;
        }
        Map<Long, InterviewReportDimension> previousScores = reportDimensionMapper.selectList(
                        new LambdaQueryWrapper<InterviewReportDimension>()
                                .eq(InterviewReportDimension::getReportId, previous.getId()))
                .stream()
                .collect(Collectors.toMap(InterviewReportDimension::getDimensionId,
                        Function.identity(), (a, b) -> a));
        Set<Long> dimensionIds = new HashSet<>();
        dimensionIds.addAll(currentScores.keySet());
        dimensionIds.addAll(previousScores.keySet());
        List<InterviewHistoryComparisonVO.DimensionDelta> deltas = dimensionIds.stream()
                .sorted()
                .map(dimensionId -> {
                    InterviewReportDimension current = currentScores.get(dimensionId);
                    InterviewReportDimension prior = previousScores.get(dimensionId);
                    BigDecimal currentScore = current == null ? null : current.getScore();
                    BigDecimal previousScore = prior == null ? null : prior.getScore();
                    BigDecimal delta = currentScore == null || previousScore == null
                            ? null : currentScore.subtract(previousScore);
                    return new InterviewHistoryComparisonVO.DimensionDelta(
                            String.valueOf(dimensionId), previousScore, currentScore, delta);
                })
                .toList();
        BigDecimal scoreDelta = report.getTotalScore() == null || previous.getTotalScore() == null
                ? null : report.getTotalScore().subtract(previous.getTotalScore());
        return new InterviewHistoryComparisonVO(
                String.valueOf(previous.getId()),
                previous.getTotalScore(),
                scoreDelta,
                deltas
        );
    }

    public PageResult<InterviewReportSummaryVO> reports(Long studentId, Long subjectId,
                                                         String difficulty,
                                                         long page, long pageSize) {
        LambdaQueryWrapper<InterviewReport> wrapper = new LambdaQueryWrapper<InterviewReport>()
                .eq(InterviewReport::getStudentId, studentId);
        if (subjectId != null) {
            wrapper.eq(InterviewReport::getSubjectId, subjectId);
        }
        if (difficulty != null && !difficulty.isBlank()) {
            String normalized = difficulty.trim();
            if (!Set.of("easy", "medium", "hard").contains(normalized)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "难度只能为 easy/medium/hard");
            }
            wrapper.eq(InterviewReport::getDifficulty, normalized);
        }
        wrapper.orderByDesc(InterviewReport::getGeneratedAt);
        Page<InterviewReport> result = reportMapper.selectPage(
                new Page<>(Math.max(1, page), Math.min(100, Math.max(1, pageSize))), wrapper);
        Map<Long, Subject> subjects = subjects(result.getRecords().stream()
                .map(InterviewReport::getSubjectId).filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        return PageResult.from(result, report -> new InterviewReportSummaryVO(
                String.valueOf(report.getId()),
                String.valueOf(report.getInterviewSessionId()),
                idString(report.getSubjectId()),
                subjects.get(report.getSubjectId()) == null ? null
                        : subjects.get(report.getSubjectId()).getName(),
                report.getDifficulty(),
                report.getTotalScore(),
                report.getDimensionCount() == null ? 0 : report.getDimensionCount(),
                toInstant(report.getGeneratedAt()),
                false
        ));
    }

    private List<InterviewQuestion> selectQuestions(List<InterviewQuestion> pool, int count) {
        Map<Long, List<InterviewQuestion>> groups = pool.stream()
                .collect(Collectors.groupingBy(InterviewQuestion::getDimensionId));
        List<List<InterviewQuestion>> groupList = new ArrayList<>(groups.values());
        groupList.forEach(Collections::shuffle);
        Collections.shuffle(groupList);
        List<InterviewQuestion> selected = new ArrayList<>();
        Set<Long> selectedIds = new HashSet<>();
        for (List<InterviewQuestion> group : groupList) {
            if (selected.size() >= count) break;
            InterviewQuestion question = group.get(0);
            if (selectedIds.add(question.getId())) {
                selected.add(question);
            }
        }
        List<InterviewQuestion> remaining = new ArrayList<>(pool);
        Collections.shuffle(remaining);
        for (InterviewQuestion question : remaining) {
            if (selected.size() >= count) break;
            if (selectedIds.add(question.getId())) {
                selected.add(question);
            }
        }
        return selected;
    }

    private InterviewSession requireSession(Long studentId, Long sessionId) {
        InterviewSession session = sessionMapper.selectById(sessionId);
        if (session == null || !Objects.equals(session.getStudentId(), studentId)) {
            throw new BizException(ErrorCode.INTERVIEW_SESSION_NOT_FOUND);
        }
        return session;
    }

    private List<InterviewSessionQuestion> sessionQuestions(Long sessionId) {
        return sessionQuestionMapper.selectList(new LambdaQueryWrapper<InterviewSessionQuestion>()
                .eq(InterviewSessionQuestion::getInterviewSessionId, sessionId)
                .orderByAsc(InterviewSessionQuestion::getQuestionOrder));
    }

    private List<InterviewQuestionVO> toQuestionVOs(List<InterviewSessionQuestion> questions) {
        Set<Long> dimensionIds = questions.stream().map(InterviewSessionQuestion::getDimensionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, AbilityDimension> dimensions = dimensions(dimensionIds);
        return questions.stream().map(question -> new InterviewQuestionVO(
                String.valueOf(question.getInterviewQuestionId()),
                question.getQuestionOrder() == null ? 0 : question.getQuestionOrder(),
                question.getStemSnapshot(),
                idString(question.getDimensionId()),
                dimensionName(dimensions, question.getDimensionId()),
                question.getStudentAnswer(),
                question.getAnswerSource(),
                question.getScore(),
                question.getAiComment(),
                toInstant(question.getAnsweredAt()),
                toInstant(question.getGradedAt())
        )).toList();
    }

    private InterviewSessionVO toSessionVO(InterviewSession session) {
        Subject subject = subjectMapper.selectById(session.getSubjectId());
        return toSessionVO(session, subject);
    }

    private InterviewSessionVO toSessionVO(InterviewSession session, Subject subject) {
        InterviewReport report = findReportBySession(session.getId());
        return new InterviewSessionVO(
                String.valueOf(session.getId()),
                session.getClientSessionKey(),
                idString(session.getSubjectId()),
                subject == null ? null : subject.getName(),
                session.getDifficulty(),
                session.getQuestionCount() == null ? 0 : session.getQuestionCount(),
                Integer.valueOf(1).equals(session.getRecordingConsent()),
                session.getStatus(),
                session.getQuotaDate() == null ? null : session.getQuotaDate().toString(),
                toInstant(session.getStartedAt()),
                toInstant(session.getExpiresAt()),
                toInstant(session.getEndedAt()),
                session.getTotalScore(),
                report == null ? null : String.valueOf(report.getId())
        );
    }

    private InterviewReport findReportBySession(Long sessionId) {
        return reportMapper.selectOne(new LambdaQueryWrapper<InterviewReport>()
                .eq(InterviewReport::getInterviewSessionId, sessionId));
    }

    public InterviewQuotaVO quota(Long studentId) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        long used = nz(sessionMapper.countByStudentAndQuotaDate(studentId, today));
        return new InterviewQuotaVO(today.toString(), DAILY_LIMIT, used,
                Math.max(0, DAILY_LIMIT - used));
    }

    private Map<Long, Subject> subjects(Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return subjectMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Subject::getId, Function.identity()));
    }

    private Map<Long, AbilityDimension> dimensions(Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return dimensionMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(AbilityDimension::getId, Function.identity()));
    }

    private static String dimensionName(Map<Long, AbilityDimension> dimensions, Long id) {
        AbilityDimension dimension = dimensions.get(id);
        return dimension == null ? null : dimension.getName();
    }

    private static String normalizeDifficulty(String value) {
        if (value == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请选择难度");
        }
        String difficulty = value.trim();
        if (!"easy".equals(difficulty) && !"medium".equals(difficulty) && !"hard".equals(difficulty)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "难度只能为 easy/medium/hard");
        }
        return difficulty;
    }

    private static double similarity(String reference, String answer) {
        String ref = normalize(reference);
        String ans = normalize(answer);
        if (ref.isEmpty() || ans.isEmpty()) {
            return 0;
        }
        if (ref.equals(ans)) {
            return 1;
        }
        Set<String> refBigrams = bigrams(ref);
        Set<String> ansBigrams = bigrams(ans);
        if (refBigrams.isEmpty()) {
            return 0;
        }
        long hit = refBigrams.stream().filter(ansBigrams::contains).count();
        return Math.min(1.0, hit * 1.15 / refBigrams.size());
    }

    private static Set<String> bigrams(String value) {
        Set<String> result = new HashSet<>();
        for (int i = 0; i < value.length() - 1; i++) {
            result.add(value.substring(i, i + 2));
        }
        if (result.isEmpty() && !value.isEmpty()) {
            result.add(value);
        }
        return result;
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("[\\p{Punct}\\s，。；：！？、（）【】《》…—]", "").toLowerCase();
    }

    private static LocalDateTime parseDateStart(String value) {
        if (!hasText(value)) return null;
        try {
            return LocalDate.parse(value.trim()).atStartOfDay(BUSINESS_ZONE)
                    .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (Exception e) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "date_from 格式应为 YYYY-MM-DD");
        }
    }

    private static LocalDateTime parseDateEnd(String value) {
        if (!hasText(value)) return null;
        try {
            return LocalDate.parse(value.trim()).plusDays(1).atStartOfDay(BUSINESS_ZONE)
                    .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (Exception e) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "date_to 格式应为 YYYY-MM-DD");
        }
    }

    private static String scoreText(BigDecimal value) {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }

    private static String idString(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static long nz(Long value) {
        return value == null ? 0L : value;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
