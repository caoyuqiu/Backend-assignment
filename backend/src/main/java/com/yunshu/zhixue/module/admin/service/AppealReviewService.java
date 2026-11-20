package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.AppealReviewRequest;
import com.yunshu.zhixue.module.admin.entity.Appeal;
import com.yunshu.zhixue.module.admin.entity.PracticeAnswer;
import com.yunshu.zhixue.module.admin.entity.PracticeSession;
import com.yunshu.zhixue.module.admin.entity.QuestionOption;
import com.yunshu.zhixue.module.admin.entity.QuestionScoringPoint;
import com.yunshu.zhixue.module.admin.entity.ShortAnswerGrading;
import com.yunshu.zhixue.module.admin.entity.Student;
import com.yunshu.zhixue.module.admin.entity.StudentMessage;
import com.yunshu.zhixue.module.admin.entity.WrongQuestion;
import com.yunshu.zhixue.module.student.entity.StudentPracticeAttempt;
import com.yunshu.zhixue.module.student.mapper.StudentPracticeAttemptMapper;
import com.yunshu.zhixue.module.admin.mapper.AppealMapper;
import com.yunshu.zhixue.module.admin.mapper.PracticeAnswerMapper;
import com.yunshu.zhixue.module.admin.mapper.PracticeSessionMapper;
import com.yunshu.zhixue.module.admin.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.module.admin.mapper.QuestionScoringPointMapper;
import com.yunshu.zhixue.module.admin.mapper.ShortAnswerGradingMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentMessageMapper;
import com.yunshu.zhixue.module.admin.mapper.WrongQuestionMapper;
import com.yunshu.zhixue.module.admin.vo.AppealAdminSummaryVO;
import com.yunshu.zhixue.module.admin.vo.AppealDetailVO;
import com.yunshu.zhixue.module.admin.vo.AppealGradingVO;
import com.yunshu.zhixue.module.admin.vo.AppealPracticeAnswerVO;
import com.yunshu.zhixue.module.admin.vo.AppealScoringPointVO;
import com.yunshu.zhixue.module.admin.vo.AppealStudentVO;
import com.yunshu.zhixue.module.admin.vo.AppealVO;
import com.yunshu.zhixue.module.admin.vo.QuestionSnapshotVO;
import com.yunshu.zhixue.module.admin.vo.SnapshotOptionVO;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.Question;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import com.yunshu.zhixue.security.AuthContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 批改复核中心（A12）：申诉列表、详情、复核改分与回写。
 */
@Service
@RequiredArgsConstructor
public class AppealReviewService {

    private final AppealMapper appealMapper;
    private final ShortAnswerGradingMapper gradingMapper;
    private final PracticeAnswerMapper practiceAnswerMapper;
    private final PracticeSessionMapper practiceSessionMapper;
    private final WrongQuestionMapper wrongQuestionMapper;
    private final StudentMessageMapper studentMessageMapper;
    private final StudentPracticeAttemptMapper practiceAttemptMapper;
    private final StudentMapper studentMapper;
    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;
    private final QuestionScoringPointMapper questionScoringPointMapper;
    private final AbilityDimensionMapper dimensionMapper;
    private final OperationLogService operationLogService;
    private final ObjectMapper objectMapper;

    public PageResult<AppealAdminSummaryVO> list(String status, Long subjectId, String keyword,
                                                 String dateFrom, String dateTo,
                                                 long page, long pageSize) {
        LocalDateTime from = parseDateStart(dateFrom);
        LocalDateTime toExclusive = parseDateEnd(dateTo);
        LambdaQueryWrapper<Appeal> wrapper = new LambdaQueryWrapper<>();
        if (hasText(status)) {
            wrapper.eq(Appeal::getStatus, status.trim());
        }
        if (subjectId != null) {
            wrapper.apply("EXISTS (SELECT 1 FROM questions q JOIN stages s ON q.stage_id = s.id "
                    + "WHERE q.id = appeals.question_id AND s.subject_id = {0})", subjectId);
        }
        if (hasText(keyword)) {
            String value = keyword.trim();
            wrapper.and(w -> w
                    .apply("EXISTS (SELECT 1 FROM questions q WHERE q.id = appeals.question_id "
                            + "AND q.stem LIKE CONCAT('%', {0}, '%'))", value)
                    .or()
                    .apply("EXISTS (SELECT 1 FROM students st WHERE st.id = appeals.student_id "
                            + "AND st.nickname LIKE CONCAT('%', {0}, '%'))", value));
        }
        if (from != null) {
            wrapper.ge(Appeal::getCreatedAt, from);
        }
        if (toExclusive != null) {
            wrapper.lt(Appeal::getCreatedAt, toExclusive);
        }
        wrapper.last("ORDER BY (status = 'pending') DESC, created_at DESC");
        Page<Appeal> result = appealMapper.selectPage(new Page<>(page, pageSize), wrapper);

        Set<Long> studentIds = result.getRecords().stream().map(Appeal::getStudentId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Student> students = studentIds.isEmpty() ? Map.of()
                : studentMapper.selectBatchIds(studentIds).stream()
                        .collect(Collectors.toMap(Student::getId, Function.identity()));
        Set<Long> questionIds = result.getRecords().stream().map(Appeal::getQuestionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Question> questions = questionIds.isEmpty() ? Map.of()
                : questionMapper.selectBatchIds(questionIds).stream()
                        .collect(Collectors.toMap(Question::getId, Function.identity()));

        return PageResult.from(result, appeal -> {
            Student student = students.get(appeal.getStudentId());
            Question question = questions.get(appeal.getQuestionId());
            return new AppealAdminSummaryVO(
                    String.valueOf(appeal.getId()),
                    idString(appeal.getStudentId()),
                    student == null ? null : student.getNickname(),
                    idString(appeal.getQuestionId()),
                    question == null ? null : question.getStem(),
                    appeal.getOriginalScore(),
                    Integer.valueOf(1).equals(appeal.getOriginalIsCorrect()),
                    appeal.getStatus(),
                    toInstant(appeal.getCreatedAt())
            );
        });
    }

    public AppealDetailVO detail(Long appealId) {
        Appeal appeal = requireAppeal(appealId);
        Student student = studentMapper.selectById(appeal.getStudentId());
        ShortAnswerGrading grading = gradingMapper.selectById(appeal.getShortAnswerGradingId());
        if (grading == null) {
            throw new BizException(ErrorCode.APPEAL_NOT_FOUND, "申诉对应的判分记录不存在");
        }
        PracticeAnswer practiceAnswer = practiceAnswerMapper.selectOne(
                new LambdaQueryWrapper<PracticeAnswer>()
                        .eq(PracticeAnswer::getShortAnswerGradingId, appeal.getShortAnswerGradingId()));
        Question question = questionMapper.selectById(appeal.getQuestionId());
        AbilityDimension dimension = dimensionMapper.selectById(
                practiceAnswer != null ? practiceAnswer.getDimensionId()
                        : question == null ? null : question.getDimensionId());

        Map<String, Object> snapshot = readMap(practiceAnswer == null ? null : practiceAnswer.getQuestionSnapshot());
        List<Map<String, Object>> snapshotPoints = mapList(snapshot == null ? null : snapshot.get("scoring_points"));
        List<Map<String, Object>> hitPoints = mapList(readValue(
                hasText(grading.getHitPoints()) ? grading.getHitPoints()
                        : practiceAnswer == null ? null : practiceAnswer.getHitPoints()));

        QuestionSnapshotVO questionSnapshot = buildSnapshot(appeal, practiceAnswer, question, dimension,
                snapshot, grading);
        List<AppealScoringPointVO> scoringPoints = buildScoringPoints(snapshotPoints, question, hitPoints);
        AppealPracticeAnswerVO practiceAnswerVO = practiceAnswer == null ? null
                : new AppealPracticeAnswerVO(
                        String.valueOf(practiceAnswer.getId()),
                        idString(practiceAnswer.getPracticeSessionId()),
                        readValue(practiceAnswer.getStudentAnswer()),
                        toBoolean(practiceAnswer.getIsCorrect()),
                        practiceAnswer.getScore(),
                        practiceAnswer.getGradingStatus(),
                        practiceAnswer.getAiComment(),
                        readValue(practiceAnswer.getHitPoints()),
                        toInstant(practiceAnswer.getAnsweredAt()),
                        toInstant(practiceAnswer.getGradedAt()));
        AppealGradingVO gradingVO = new AppealGradingVO(
                String.valueOf(grading.getId()),
                grading.getScore(),
                grading.getFullScore(),
                grading.getPassRatio(),
                Integer.valueOf(1).equals(grading.getIsCorrect()),
                grading.getAiComment(),
                readValue(grading.getHitPoints()),
                toInstant(grading.getGradedAt()),
                toInstant(grading.getCreatedAt()));
        AppealStudentVO studentVO = student == null ? null
                : new AppealStudentVO(String.valueOf(student.getId()), student.getNickname(),
                        maskPhone(student.getPhone()));
        return new AppealDetailVO(toVO(appeal), studentVO, questionSnapshot, practiceAnswerVO,
                gradingVO, scoringPoints);
    }

    @Transactional
    public AppealVO review(Long appealId, AppealReviewRequest request, HttpServletRequest servletRequest) {
        Appeal appeal = requireAppeal(appealId);
        if (!"pending".equals(appeal.getStatus())) {
            throw new BizException(ErrorCode.APPEAL_NOT_PENDING);
        }
        String decision = request.getDecision() == null ? "" : request.getDecision().trim();
        if (!"approved".equals(decision) && !"rejected".equals(decision)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "decision 只能为 approved 或 rejected");
        }
        String reviewComment = trimToNull(request.getReviewComment());
        if (reviewComment == null) {
            throw new BizException(ErrorCode.REVIEW_COMMENT_REQUIRED);
        }
        ShortAnswerGrading grading = gradingMapper.selectById(appeal.getShortAnswerGradingId());
        if (grading == null) {
            throw new BizException(ErrorCode.APPEAL_NOT_FOUND, "申诉对应的判分记录不存在");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Long reviewerId = AuthContext.currentId();
        Map<String, Object> logDetail = new LinkedHashMap<>();
        logDetail.put("appeal_id", String.valueOf(appealId));
        logDetail.put("decision", decision);
        logDetail.put("original_score", appeal.getOriginalScore());
        logDetail.put("review_comment", reviewComment);

        if ("approved".equals(decision)) {
            BigDecimal revisedScore = request.getRevisedScore();
            if (revisedScore == null) {
                throw new BizException(ErrorCode.REVISED_SCORE_REQUIRED);
            }
            BigDecimal fullScore = grading.getFullScore() == null ? BigDecimal.ZERO : grading.getFullScore();
            if (revisedScore.compareTo(BigDecimal.ZERO) < 0 || revisedScore.compareTo(fullScore) > 0) {
                throw new BizException(ErrorCode.REVISED_SCORE_INVALID);
            }
            if (appeal.getOriginalScore() != null
                    && revisedScore.compareTo(appeal.getOriginalScore()) == 0) {
                throw new BizException(ErrorCode.APPEAL_SCORE_UNCHANGED);
            }
            boolean revisedCorrect = request.getRevisedIsCorrect() != null
                    ? request.getRevisedIsCorrect()
                    : isPass(revisedScore, fullScore, grading.getPassRatio());
            int revisedCorrectValue = revisedCorrect ? 1 : 0;

            appealMapper.update(null, new UpdateWrapper<Appeal>()
                    .eq("id", appealId)
                    .set("status", "approved")
                    .set("revised_score", revisedScore)
                    .set("revised_is_correct", revisedCorrectValue)
                    .set("review_comment", reviewComment)
                    .set("reviewer_id", reviewerId)
                    .set("reviewed_at", now));
            gradingMapper.update(null, new UpdateWrapper<ShortAnswerGrading>()
                    .eq("id", grading.getId())
                    .set("score", revisedScore)
                    .set("is_correct", revisedCorrectValue));
            practiceAttemptMapper.update(null, new UpdateWrapper<StudentPracticeAttempt>()
                    .eq("short_answer_grading_id", grading.getId())
                    .set("score", revisedScore)
                    .set("is_correct", revisedCorrectValue));

            PracticeAnswer practiceAnswer = practiceAnswerMapper.selectOne(
                    new LambdaQueryWrapper<PracticeAnswer>()
                            .eq(PracticeAnswer::getShortAnswerGradingId, appeal.getShortAnswerGradingId()));
            boolean practiceAnswerUpdated = false;
            boolean sessionRecalculated = false;
            String wrongQuestionAction = "none";
            if (practiceAnswer != null) {
                practiceAnswerMapper.update(null, new UpdateWrapper<PracticeAnswer>()
                        .eq("id", practiceAnswer.getId())
                        .set("score", revisedScore)
                        .set("is_correct", revisedCorrectValue));
                practiceAnswerUpdated = true;
                if (practiceAnswer.getPracticeSessionId() != null) {
                    recalculateSession(practiceAnswer.getPracticeSessionId());
                    sessionRecalculated = true;
                }
                wrongQuestionAction = updateWrongQuestion(appeal.getStudentId(), appeal.getQuestionId(),
                        revisedCorrect, now);
            }
            logDetail.put("revised_score", revisedScore);
            logDetail.put("revised_is_correct", revisedCorrect);
            logDetail.put("practice_answer_updated", practiceAnswerUpdated);
            logDetail.put("session_recalculated", sessionRecalculated);
            logDetail.put("wrong_question_action", wrongQuestionAction);
            sendResultMessage(appeal, true, revisedScore, reviewComment);
        } else {
            appealMapper.update(null, new UpdateWrapper<Appeal>()
                    .eq("id", appealId)
                    .set("status", "rejected")
                    .set("revised_score", null)
                    .set("revised_is_correct", null)
                    .set("review_comment", reviewComment)
                    .set("reviewer_id", reviewerId)
                    .set("reviewed_at", now));
            logDetail.put("revised_score", null);
            sendResultMessage(appeal, false, null, reviewComment);
        }
        operationLogService.record("appeal.review", "appeal", String.valueOf(appealId),
                "success", logDetail, servletRequest);
        return toVO(requireAppeal(appealId));
    }

    private QuestionSnapshotVO buildSnapshot(Appeal appeal, PracticeAnswer practiceAnswer,
                                             Question question, AbilityDimension dimension,
                                             Map<String, Object> snapshot,
                                             ShortAnswerGrading grading) {
        String questionType = snapshot == null ? null : asString(snapshot.get("question_type"));
        if (questionType == null && practiceAnswer != null) {
            questionType = practiceAnswer.getQuestionType();
        }
        if (questionType == null && question != null) {
            questionType = question.getQuestionType();
        }
        String stem = snapshot == null ? null : asString(snapshot.get("stem"));
        if (stem == null && question != null) {
            stem = question.getStem();
        }
        String analysis = snapshot == null ? null : asString(snapshot.get("analysis"));
        if (analysis == null && question != null) {
            analysis = question.getAnalysis();
        }
        String referenceAnswer = snapshot == null ? null : asString(snapshot.get("reference_answer"));
        if (referenceAnswer == null && question != null) {
            referenceAnswer = question.getReferenceAnswer();
        }
        Long dimensionId = practiceAnswer != null ? practiceAnswer.getDimensionId()
                : question == null ? null : question.getDimensionId();
        List<SnapshotOptionVO> options = new ArrayList<>();
        if (snapshot != null && snapshot.get("options") instanceof List<?> rawOptions) {
            for (Object raw : rawOptions) {
                if (raw instanceof Map<?, ?> option) {
                    options.add(new SnapshotOptionVO(
                            firstString(option.get("key"), option.get("option_key")),
                            asString(option.get("content")),
                            firstBoolean(option.get("correct"), option.get("is_correct"))));
                }
            }
        } else if (question != null) {
            options = questionOptionMapper.selectList(new LambdaQueryWrapper<QuestionOption>()
                            .eq(QuestionOption::getQuestionId, question.getId())
                            .orderByAsc(QuestionOption::getSortOrder))
                    .stream()
                    .map(option -> new SnapshotOptionVO(option.getOptionKey(), option.getContent(),
                            Integer.valueOf(1).equals(option.getIsCorrect())))
                    .toList();
        }
        Object correctAnswer = snapshot == null ? null : snapshot.get("correct_answer");
        BigDecimal fullScore = snapshot == null ? null : asDecimal(snapshot.get("full_score"));
        if (fullScore == null && practiceAnswer != null) {
            fullScore = practiceAnswer.getFullScore();
        }
        if (fullScore == null) {
            fullScore = grading.getFullScore();
        }
        BigDecimal passRatio = snapshot == null ? null : asDecimal(snapshot.get("pass_ratio"));
        if (passRatio == null && practiceAnswer != null) {
            passRatio = practiceAnswer.getPassRatio();
        }
        if (passRatio == null) {
            passRatio = grading.getPassRatio();
        }
        return new QuestionSnapshotVO(
                idString(appeal.getQuestionId()),
                questionType,
                idString(dimensionId),
                dimension == null ? null : dimension.getName(),
                stem,
                options,
                correctAnswer,
                analysis,
                referenceAnswer,
                fullScore,
                passRatio
        );
    }

    private List<AppealScoringPointVO> buildScoringPoints(List<Map<String, Object>> snapshotPoints,
                                                          Question question,
                                                          List<Map<String, Object>> hitPoints) {
        List<Map<String, Object>> sourcePoints = snapshotPoints;
        if (sourcePoints == null || sourcePoints.isEmpty()) {
            sourcePoints = question == null ? List.of()
                    : questionScoringPointMapper.selectList(new LambdaQueryWrapper<QuestionScoringPoint>()
                            .eq(QuestionScoringPoint::getQuestionId, question.getId())
                            .orderByAsc(QuestionScoringPoint::getSortOrder))
                    .stream()
                    .map(point -> {
                        Map<String, Object> map = new LinkedHashMap<>();
                        map.put("content", point.getContent());
                        map.put("score", point.getScore());
                        return map;
                    })
                    .toList();
        }
        List<AppealScoringPointVO> result = new ArrayList<>();
        for (Map<String, Object> point : sourcePoints) {
            String content = asString(point.get("content"));
            Boolean hit = null;
            for (Map<String, Object> hitPoint : hitPoints) {
                if (Objects.equals(content, asString(hitPoint.get("content")))) {
                    hit = asBoolean(hitPoint.get("hit"));
                    break;
                }
            }
            result.add(new AppealScoringPointVO(content, asDecimal(point.get("score")), hit));
        }
        return result;
    }

    private void recalculateSession(Long sessionId) {
        PracticeSession session = practiceSessionMapper.selectById(sessionId);
        if (session == null) {
            return;
        }
        List<PracticeAnswer> answers = practiceAnswerMapper.selectList(
                new LambdaQueryWrapper<PracticeAnswer>()
                        .eq(PracticeAnswer::getPracticeSessionId, sessionId));
        int answered = 0;
        int correct = 0;
        int wrong = 0;
        int ungraded = 0;
        BigDecimal score = BigDecimal.ZERO;
        for (PracticeAnswer answer : answers) {
            boolean unanswered = "unanswered".equals(answer.getGradingStatus());
            if (!unanswered) {
                answered++;
            }
            if (answer.getIsCorrect() != null) {
                if (Integer.valueOf(1).equals(answer.getIsCorrect())) {
                    correct++;
                } else {
                    wrong++;
                }
            } else if (!unanswered) {
                ungraded++;
            }
            if (answer.getScore() != null) {
                score = score.add(answer.getScore());
            }
        }
        int total = session.getTotalQuestions() == null ? answers.size() : session.getTotalQuestions();
        int unanswered = Math.max(0, total - answered);
        practiceSessionMapper.update(null, new UpdateWrapper<PracticeSession>()
                .eq("id", sessionId)
                .set("answered_count", answered)
                .set("correct_count", correct)
                .set("wrong_count", wrong)
                .set("ungraded_count", ungraded)
                .set("unanswered_count", unanswered)
                .set("score", score));
    }

    private String updateWrongQuestion(Long studentId, Long questionId, boolean correct, LocalDateTime now) {
        WrongQuestion wrongQuestion = wrongQuestionMapper.selectOne(new LambdaQueryWrapper<WrongQuestion>()
                .eq(WrongQuestion::getStudentId, studentId)
                .eq(WrongQuestion::getQuestionId, questionId));
        if (correct) {
            if (wrongQuestion == null || "removed".equals(wrongQuestion.getStatus())) {
                return "none";
            }
            int consecutive = nz(wrongQuestion.getConsecutiveCorrectCount()) + 1;
            UpdateWrapper<WrongQuestion> update = new UpdateWrapper<WrongQuestion>()
                    .eq("id", wrongQuestion.getId())
                    .set("consecutive_correct_count", consecutive)
                    .set("last_correct_at", now);
            if (consecutive >= 3) {
                update.set("status", "mastered").set("mastered_at", now);
            }
            wrongQuestionMapper.update(null, update);
            return "consecutive_correct";
        }
        if (wrongQuestion == null) {
            WrongQuestion created = new WrongQuestion();
            created.setStudentId(studentId);
            created.setQuestionId(questionId);
            created.setStatus("pending_review");
            created.setWrongCount(1);
            created.setConsecutiveCorrectCount(0);
            created.setLastWrongAt(now);
            wrongQuestionMapper.insert(created);
            return "created";
        }
        wrongQuestionMapper.update(null, new UpdateWrapper<WrongQuestion>()
                .eq("id", wrongQuestion.getId())
                .set("status", "pending_review")
                .set("wrong_count", nz(wrongQuestion.getWrongCount()) + 1)
                .set("consecutive_correct_count", 0)
                .set("last_wrong_at", now)
                .set("mastered_at", null)
                .set("removed_at", null));
        return "updated";
    }

    private void sendResultMessage(Appeal appeal, boolean approved, BigDecimal revisedScore,
                                   String reviewComment) {
        StudentMessage message = new StudentMessage();
        message.setStudentId(appeal.getStudentId());
        message.setMessageType("appeal_result");
        message.setTitle("简答申诉复核结果");
        if (approved) {
            message.setContent("你的简答申诉已通过，本题得分由 " + scoreText(appeal.getOriginalScore())
                    + " 分调整为 " + scoreText(revisedScore) + " 分。复核意见：" + reviewComment);
        } else {
            message.setContent("你的简答申诉未通过，维持原分 " + scoreText(appeal.getOriginalScore())
                    + " 分。复核意见：" + reviewComment);
        }
        message.setRelatedType("appeal");
        message.setRelatedId(appeal.getId());
        message.setIsRead(0);
        studentMessageMapper.insert(message);
    }

    private Appeal requireAppeal(Long appealId) {
        Appeal appeal = appealMapper.selectById(appealId);
        if (appeal == null) {
            throw new BizException(ErrorCode.APPEAL_NOT_FOUND);
        }
        return appeal;
    }

    private AppealVO toVO(Appeal appeal) {
        return new AppealVO(
                String.valueOf(appeal.getId()),
                idString(appeal.getStudentId()),
                idString(appeal.getShortAnswerGradingId()),
                idString(appeal.getQuestionId()),
                appeal.getReason(),
                appeal.getStatus(),
                appeal.getOriginalScore(),
                Integer.valueOf(1).equals(appeal.getOriginalIsCorrect()),
                appeal.getRevisedScore(),
                appeal.getRevisedIsCorrect() == null ? null : Integer.valueOf(1).equals(appeal.getRevisedIsCorrect()),
                idString(appeal.getReviewerId()),
                appeal.getReviewComment(),
                toInstant(appeal.getReviewedAt()),
                toInstant(appeal.getCreatedAt()),
                toInstant(appeal.getUpdatedAt())
        );
    }

    private Map<String, Object> readMap(String json) {
        Object value = readValue(json);
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, item) -> result.put(String.valueOf(key), item));
            return result;
        }
        return null;
    }

    private Object readValue(String json) {
        if (!hasText(json)) {
            return null;
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Object>() {
            });
        } catch (Exception e) {
            return json;
        }
    }

    private List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> row = new LinkedHashMap<>();
                map.forEach((key, valueItem) -> row.put(String.valueOf(key), valueItem));
                result.add(row);
            }
        }
        return result;
    }

    private static boolean isPass(BigDecimal score, BigDecimal fullScore, BigDecimal passRatio) {
        BigDecimal ratio = passRatio == null ? BigDecimal.valueOf(60) : passRatio;
        return score.multiply(BigDecimal.valueOf(100))
                .compareTo(fullScore.multiply(ratio)) >= 0;
    }

    private static LocalDateTime parseDateStart(String value) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim()).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "date_from 格式应为 YYYY-MM-DD");
        }
    }

    private static LocalDateTime parseDateEnd(String value) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim()).plusDays(1).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "date_to 格式应为 YYYY-MM-DD");
        }
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String firstString(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return String.valueOf(value);
            }
        }
        return null;
    }

    private static Boolean asBoolean(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.intValue() == 1;
        }
        if (value instanceof String text) {
            return "true".equalsIgnoreCase(text) || "1".equals(text);
        }
        return null;
    }

    private static Boolean firstBoolean(Object... values) {
        for (Object value : values) {
            Boolean result = asBoolean(value);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private static BigDecimal asDecimal(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Boolean toBoolean(Integer value) {
        return value == null ? null : Integer.valueOf(1).equals(value);
    }

    private static String scoreText(BigDecimal value) {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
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

    private static int nz(Integer value) {
        return value == null ? 0 : value;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
