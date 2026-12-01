package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.Appeal;
import com.yunshu.zhixue.module.admin.entity.PracticeAnswer;
import com.yunshu.zhixue.module.admin.entity.PracticeSession;
import com.yunshu.zhixue.module.admin.entity.QuestionOption;
import com.yunshu.zhixue.module.admin.entity.QuestionScoringPoint;
import com.yunshu.zhixue.module.admin.entity.ShortAnswerGrading;
import com.yunshu.zhixue.module.admin.entity.StudentLearningEvent;
import com.yunshu.zhixue.module.admin.entity.WrongQuestion;
import com.yunshu.zhixue.module.admin.mapper.AppealMapper;
import com.yunshu.zhixue.module.admin.mapper.PracticeAnswerMapper;
import com.yunshu.zhixue.module.admin.mapper.PracticeSessionMapper;
import com.yunshu.zhixue.module.admin.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.module.admin.mapper.QuestionScoringPointMapper;
import com.yunshu.zhixue.module.admin.mapper.ShortAnswerGradingMapper;
import com.yunshu.zhixue.module.admin.mapper.StudentLearningEventMapper;
import com.yunshu.zhixue.module.admin.mapper.WrongQuestionMapper;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.Question;
import com.yunshu.zhixue.module.publicapi.entity.Stage;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.StageMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.module.student.dto.PracticeGradeRequest;
import com.yunshu.zhixue.module.student.dto.PracticeStartRequest;
import com.yunshu.zhixue.module.student.dto.PracticeSubmissionRequest;
import com.yunshu.zhixue.module.student.dto.PracticeTicket;
import com.yunshu.zhixue.module.student.entity.StudentPracticeAttempt;
import com.yunshu.zhixue.module.student.entity.StudentPracticedQuestion;
import com.yunshu.zhixue.module.student.mapper.StudentPracticeAttemptMapper;
import com.yunshu.zhixue.module.student.mapper.StudentPracticedQuestionMapper;
import com.yunshu.zhixue.module.student.vo.AppealBriefVO;
import com.yunshu.zhixue.module.student.vo.PracticeAnswerDetailVO;
import com.yunshu.zhixue.module.student.vo.PracticeAnswerStateVO;
import com.yunshu.zhixue.module.student.vo.PracticeGradeVO;
import com.yunshu.zhixue.module.student.vo.PracticeHitPointVO;
import com.yunshu.zhixue.module.student.vo.PracticeQuestionOptionVO;
import com.yunshu.zhixue.module.student.vo.PracticeQuestionVO;
import com.yunshu.zhixue.module.student.vo.PracticeQuotaVO;
import com.yunshu.zhixue.module.student.vo.PracticeSessionDetailVO;
import com.yunshu.zhixue.module.student.vo.PracticeSessionSummaryVO;
import com.yunshu.zhixue.module.student.vo.PracticeStartVO;
import com.yunshu.zhixue.module.student.vo.PracticeSubmissionVO;
import com.yunshu.zhixue.module.student.vo.PracticeWeakDimensionVO;
import com.yunshu.zhixue.module.student.vo.StudentQuestionOptionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学员刷题核心流程（C05 精简版）：开始练习、逐题判分。
 *
 * <p>客观题由服务端代码判分；简答题当前使用本地模拟判分（参考答案覆盖度），
 * 后续可替换为大模型判分。</p>
 */
@Service
@RequiredArgsConstructor
public class StudentPracticeService {

    private static final String TICKET_KEY_PREFIX = "ys:practice:ticket:";
    private static final String DRAFT_KEY_PREFIX = "ys:practice:draft:";
    private static final Duration TICKET_TTL = Duration.ofDays(7);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int SHORT_ANSWER_DAILY_LIMIT = 50;
    private static final int APPEAL_WINDOW_DAYS = 7;

    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper optionMapper;
    private final QuestionScoringPointMapper scoringPointMapper;
    private final StageMapper stageMapper;
    private final SubjectMapper subjectMapper;
    private final AbilityDimensionMapper dimensionMapper;
    private final ShortAnswerGradingMapper gradingMapper;
    private final StudentPracticedQuestionMapper practicedQuestionMapper;
    private final StudentPracticeAttemptMapper practiceAttemptMapper;
    private final PracticeSessionMapper practiceSessionMapper;
    private final PracticeAnswerMapper practiceAnswerMapper;
    private final WrongQuestionMapper wrongQuestionMapper;
    private final AppealMapper appealMapper;
    private final StudentLearningEventMapper learningEventMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    private record PracticeDraft(
            Long studentId,
            String mode,
            Long subjectId,
            Long stageId,
            Long dimensionId,
            Long questionId,
            String clientSessionKey,
            String practiceTicket,
            List<Long> questionIds,
            long startedAtMs,
            Map<Long, DraftAnswer> answers
    ) {
    }

    private record DraftAnswer(Object answer, PracticeGradeVO result) {
    }

    public PracticeStartVO start(Long studentId, PracticeStartRequest request) {
        String mode = request.getMode() == null ? "" : request.getMode().trim();
        if (!Set.of("sequence", "random", "wrong_review", "single_wrong").contains(mode)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "练习模式不合法");
        }
        String clientSessionKey = request.getClientSessionKey() == null
                ? "" : request.getClientSessionKey().trim();
        if (clientSessionKey.isEmpty()) {
            clientSessionKey = UUID.randomUUID().toString().replace("-", "");
        }
        if (clientSessionKey.length() > 64) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "client_session_key 过长");
        }

        String draftKey = draftKey(studentId, mode, request.getStageId(), request.getSubjectId(),
                request.getDimensionId(), request.getQuestionId());
        PracticeDraft existingDraft = loadDraft(draftKey);
        if (existingDraft != null) {
            PracticeStartVO resumed = resumeDraft(existingDraft, draftKey);
            if (resumed != null) {
                return resumed;
            }
        }

        Stage stage = null;
        Long subjectId = request.getSubjectId();
        List<Question> questions;
        int practicedCount = 0;
        int startIndex = 0;
        if ("sequence".equals(mode) || "random".equals(mode)) {
            if (request.getStageId() == null) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "请选择阶段");
            }
            stage = stageMapper.selectById(request.getStageId());
            if (stage == null) {
                throw new BizException(ErrorCode.STAGE_NOT_FOUND);
            }
            subjectId = stage.getSubjectId();
            LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<Question>()
                    .eq(Question::getStageId, stage.getId())
                    .eq(Question::getStatus, "published");
            if (request.getDimensionId() != null) {
                wrapper.eq(Question::getDimensionId, request.getDimensionId());
            }
            wrapper.orderByAsc(Question::getId);
            questions = questionMapper.selectList(wrapper);
            if (questions.isEmpty()) {
                throw new BizException(ErrorCode.NO_QUESTIONS_AVAILABLE);
            }
            Set<Long> publishedIds = questions.stream().map(Question::getId)
                    .collect(Collectors.toSet());
            Set<Long> practicedIds = practicedQuestionMapper.selectList(
                            new LambdaQueryWrapper<StudentPracticedQuestion>()
                                    .eq(StudentPracticedQuestion::getStudentId, studentId)
                                    .in(StudentPracticedQuestion::getQuestionId, publishedIds))
                    .stream()
                    .map(StudentPracticedQuestion::getQuestionId)
                    .collect(Collectors.toSet());
            practicedCount = practicedIds.size();
            if (practicedCount >= questions.size()) {
                throw new BizException(ErrorCode.STAGE_FULLY_PRACTICED);
            }
            if ("sequence".equals(mode)) {
                for (int i = 0; i < questions.size(); i++) {
                    if (!practicedIds.contains(questions.get(i).getId())) {
                        startIndex = i;
                        break;
                    }
                }
            } else {
                List<Question> unpracticed = new ArrayList<>();
                List<Question> practiced = new ArrayList<>();
                for (Question question : questions) {
                    if (practicedIds.contains(question.getId())) {
                        practiced.add(question);
                    } else {
                        unpracticed.add(question);
                    }
                }
                Collections.shuffle(unpracticed);
                Collections.shuffle(practiced);
                unpracticed.addAll(practiced);
                questions = unpracticed;
            }
        } else {
            questions = wrongReviewQuestions(studentId, mode, request, subjectId);
            if (questions.isEmpty()) {
                throw new BizException(ErrorCode.NO_WRONG_QUESTIONS);
            }
        }

        List<PracticeQuestionVO> questionVOs = questionVOs(questions);
        Instant startedAt = Instant.now();
        String ticketValue = UUID.randomUUID().toString().replace("-", "");
        Instant expiresAt = startedAt.plus(TICKET_TTL);
        List<Long> questionIds = questions.stream().map(Question::getId).toList();
        PracticeTicket ticket = new PracticeTicket(
                studentId,
                clientSessionKey,
                subjectId,
                stage == null ? null : stage.getId(),
                mode,
                questionIds,
                expiresAt,
                draftKey
        );
        try {
            redis.opsForValue().set(TICKET_KEY_PREFIX + ticketValue,
                    objectMapper.writeValueAsString(ticket), TICKET_TTL);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "练习票据创建失败");
        }
        saveDraft(new PracticeDraft(
                studentId,
                mode,
                subjectId,
                stage == null ? null : stage.getId(),
                request.getDimensionId(),
                request.getQuestionId(),
                clientSessionKey,
                ticketValue,
                questionIds,
                startedAt.toEpochMilli(),
                Map.of()
        ), draftKey);
        return new PracticeStartVO(ticketValue, clientSessionKey, mode,
                idString(subjectId), stage == null ? null : String.valueOf(stage.getId()),
                startedAt, expiresAt, startIndex, practicedCount, questions.size(),
                quota(studentId), questionVOs, List.of());
    }

    public PracticeQuotaVO quota(Long studentId) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        long used = value(gradingMapper.countQuotaUsed(studentId, today));
        return new PracticeQuotaVO(today.toString(), SHORT_ANSWER_DAILY_LIMIT, used,
                Math.max(0, SHORT_ANSWER_DAILY_LIMIT - used));
    }

    private void deleteStageDrafts(Long studentId, Long stageId) {
        for (String mode : List.of("sequence", "random")) {
            Set<String> keys = redis.keys(DRAFT_KEY_PREFIX + studentId + ":" + mode
                    + ":stage:" + stageId + ":*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        }
    }

    private String draftKey(Long studentId, String mode, Long stageId, Long subjectId,
                            Long dimensionId, Long questionId) {
        String scope;
        if ("sequence".equals(mode) || "random".equals(mode)) {
            scope = "stage:" + stageId + ":dimension:" + (dimensionId == null ? "all" : dimensionId);
        } else if ("wrong_review".equals(mode)) {
            scope = "subject:" + (subjectId == null ? "all" : subjectId);
        } else {
            scope = "question:" + questionId;
        }
        return DRAFT_KEY_PREFIX + studentId + ":" + mode + ":" + scope;
    }

    private PracticeDraft loadDraft(String key) {
        String json = redis.opsForValue().get(key);
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, PracticeDraft.class);
        } catch (Exception e) {
            return null;
        }
    }

    private void saveDraft(PracticeDraft draft, String key) {
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(draft), TICKET_TTL);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "练习进度保存失败");
        }
    }

    private PracticeStartVO resumeDraft(PracticeDraft draft, String key) {
        if (draft.questionIds() == null || draft.questionIds().isEmpty()) {
            redis.delete(key);
            return null;
        }
        Map<Long, Question> questionMap = questionMapper.selectBatchIds(draft.questionIds()).stream()
                .filter(question -> "published".equals(question.getStatus()))
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        List<Question> questions = new ArrayList<>();
        for (Long questionId : draft.questionIds()) {
            Question question = questionMap.get(questionId);
            if (question == null) {
                redis.delete(key);
                return null;
            }
            questions.add(question);
        }
        Instant expiresAt = Instant.now().plus(TICKET_TTL);
        String ticketValue = UUID.randomUUID().toString().replace("-", "");
        PracticeTicket ticket = new PracticeTicket(
                draft.studentId(),
                draft.clientSessionKey(),
                draft.subjectId(),
                draft.stageId(),
                draft.mode(),
                draft.questionIds(),
                expiresAt,
                key
        );
        try {
            redis.opsForValue().set(TICKET_KEY_PREFIX + ticketValue,
                    objectMapper.writeValueAsString(ticket), TICKET_TTL);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "练习票据创建失败");
        }
        Map<Long, DraftAnswer> answers = draft.answers() == null ? Map.of() : draft.answers();
        int startIndex = 0;
        for (int i = 0; i < draft.questionIds().size(); i++) {
            if (!answers.containsKey(draft.questionIds().get(i))) {
                startIndex = i;
                break;
            }
            startIndex = i;
        }
        List<PracticeAnswerStateVO> answerStates = new ArrayList<>();
        for (Long questionId : draft.questionIds()) {
            DraftAnswer answer = answers.get(questionId);
            if (answer != null) {
                answerStates.add(new PracticeAnswerStateVO(
                        String.valueOf(questionId), answer.answer(), answer.result()));
            }
        }
        long practicedCount = draft.stageId() == null ? 0
                : value(practicedQuestionMapper.countByStudentAndStage(
                        draft.studentId(), draft.stageId()));
        PracticeDraft updated = new PracticeDraft(
                draft.studentId(), draft.mode(), draft.subjectId(), draft.stageId(),
                draft.dimensionId(), draft.questionId(), draft.clientSessionKey(), ticketValue,
                draft.questionIds(), draft.startedAtMs(), answers
        );
        saveDraft(updated, key);
        return new PracticeStartVO(
                ticketValue,
                draft.clientSessionKey(),
                draft.mode(),
                idString(draft.subjectId()),
                idString(draft.stageId()),
                Instant.ofEpochMilli(draft.startedAtMs()),
                expiresAt,
                startIndex,
                (int) practicedCount,
                questions.size(),
                quota(draft.studentId()),
                questionVOs(questions),
                answerStates
        );
    }

    private void saveDraftAnswer(PracticeTicket ticket, Long questionId, Object answer,
                                 PracticeGradeVO result) {
        if (ticket.draftKey() == null) {
            return;
        }
        PracticeDraft draft = loadDraft(ticket.draftKey());
        if (draft == null) {
            return;
        }
        Map<Long, DraftAnswer> answers = new LinkedHashMap<>(
                draft.answers() == null ? Map.of() : draft.answers());
        answers.put(questionId, new DraftAnswer(answer, result));
        saveDraft(new PracticeDraft(
                draft.studentId(), draft.mode(), draft.subjectId(), draft.stageId(),
                draft.dimensionId(), draft.questionId(), draft.clientSessionKey(),
                draft.practiceTicket(), draft.questionIds(), draft.startedAtMs(), answers
        ), ticket.draftKey());
    }

    private List<Question> wrongReviewQuestions(Long studentId, String mode, PracticeStartRequest request,
                                                Long subjectId) {
        LambdaQueryWrapper<WrongQuestion> wrapper = new LambdaQueryWrapper<WrongQuestion>()
                .eq(WrongQuestion::getStudentId, studentId)
                .eq(WrongQuestion::getStatus, "pending_review")
                .orderByDesc(WrongQuestion::getLastWrongAt);
        if ("single_wrong".equals(mode)) {
            if (request.getQuestionId() == null) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "请选择要重练的错题");
            }
            wrapper.eq(WrongQuestion::getQuestionId, request.getQuestionId());
        }
        List<WrongQuestion> wrongs = wrongQuestionMapper.selectList(wrapper);
        if (wrongs.isEmpty()) {
            if ("single_wrong".equals(mode)) {
                throw new BizException(ErrorCode.WRONG_QUESTION_NOT_FOUND);
            }
            return List.of();
        }
        Set<Long> questionIds = wrongs.stream().map(WrongQuestion::getQuestionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Question> questionMap = questionIds.isEmpty() ? Map.of()
                : questionMapper.selectBatchIds(questionIds).stream()
                        .filter(question -> "published".equals(question.getStatus()))
                        .collect(Collectors.toMap(Question::getId, Function.identity()));
        Set<Long> stageIds = questionMap.values().stream().map(Question::getStageId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Stage> stages = stageIds.isEmpty() ? Map.of()
                : stageMapper.selectBatchIds(stageIds).stream()
                        .collect(Collectors.toMap(Stage::getId, Function.identity()));
        List<Question> result = new ArrayList<>();
        for (WrongQuestion wrong : wrongs) {
            Question question = questionMap.get(wrong.getQuestionId());
            if (question == null) {
                if ("single_wrong".equals(mode)) {
                    throw new BizException(ErrorCode.QUESTION_NOT_AVAILABLE);
                }
                continue;
            }
            Stage stage = stages.get(question.getStageId());
            Long questionSubjectId = stage == null ? null : stage.getSubjectId();
            if (subjectId != null && !Objects.equals(subjectId, questionSubjectId)) {
                continue;
            }
            result.add(question);
            if ("single_wrong".equals(mode)) {
                break;
            }
        }
        return result;
    }

    private List<PracticeQuestionVO> questionVOs(List<Question> questions) {
        Set<Long> questionIds = questions.stream().map(Question::getId).collect(Collectors.toSet());
        Map<Long, List<QuestionOption>> options = options(questionIds);
        Set<Long> dimensionIds = questions.stream().map(Question::getDimensionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, AbilityDimension> dimensions = dimensions(dimensionIds);
        List<PracticeQuestionVO> result = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            Question question = questions.get(i);
            AbilityDimension dimension = dimensions.get(question.getDimensionId());
            result.add(new PracticeQuestionVO(
                    String.valueOf(question.getId()),
                    question.getQuestionType(),
                    question.getStem(),
                    optionVOs(options.getOrDefault(question.getId(), List.of())),
                    question.getFullScore(),
                    question.getPassRatio(),
                    question.getDifficulty(),
                    idString(question.getDimensionId()),
                    dimension == null ? null : dimension.getName(),
                    i + 1
            ));
        }
        return result;
    }

    @Transactional
    public Map<String, Object> resetStage(Long studentId, Long stageId) {
        if (stageMapper.selectById(stageId) == null) {
            throw new BizException(ErrorCode.STAGE_NOT_FOUND);
        }
        deleteStageDrafts(studentId, stageId);
        int resetCount = practicedQuestionMapper.deleteByStudentAndStage(studentId, stageId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stage_id", String.valueOf(stageId));
        result.put("reset_count", resetCount);
        return result;
    }

    @Transactional
    public PracticeGradeVO grade(Long studentId, PracticeGradeRequest request) {
        PracticeTicket ticket = loadTicket(request.getPracticeTicket());
        if (!Objects.equals(ticket.studentId(), studentId)) {
            throw new BizException(ErrorCode.PRACTICE_TICKET_INVALID);
        }
        if (ticket.expiresAt() != null && ticket.expiresAt().isBefore(Instant.now())) {
            throw new BizException(ErrorCode.PRACTICE_TICKET_EXPIRED);
        }
        if (!ticket.questionIds().contains(request.getQuestionId())) {
            throw new BizException(ErrorCode.PRACTICE_QUESTION_NOT_IN_SESSION);
        }
        Question question = questionMapper.selectById(request.getQuestionId());
        if (question == null || !"published".equals(question.getStatus())) {
            throw new BizException(ErrorCode.QUESTION_NOT_FOUND);
        }
        String clientSessionKey = request.getClientSessionKey() == null
                || request.getClientSessionKey().isBlank()
                ? request.getPracticeTicket() : request.getClientSessionKey().trim();
        List<QuestionOption> options = options(Set.of(question.getId()))
                .getOrDefault(question.getId(), List.of());
        PracticeQuotaVO quota = quota(studentId);
        PracticeGradeVO result;
        Long shortAnswerGradingId = null;
        boolean quotaConsumed = false;
        if ("short_answer".equals(question.getQuestionType())) {
            String text = request.getAnswer() == null ? "" : String.valueOf(request.getAnswer()).trim();
            if (text.isEmpty()) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "请输入回答");
            }
            ShortAnswerGrading existing = gradingMapper.selectOne(
                    new LambdaQueryWrapper<ShortAnswerGrading>()
                            .eq(ShortAnswerGrading::getStudentId, studentId)
                            .eq(ShortAnswerGrading::getClientSessionKey, clientSessionKey)
                            .eq(ShortAnswerGrading::getQuestionId, question.getId())
                            .orderByDesc(ShortAnswerGrading::getId)
                            .last("LIMIT 1"));
            if (existing != null && Set.of("graded", "quota_exhausted")
                    .contains(existing.getGradingStatus())) {
                result = shortAnswerResult(existing, question, quota);
                shortAnswerGradingId = existing.getId();
                quotaConsumed = Integer.valueOf(1).equals(existing.getQuotaConsumed());
            } else if (quota.remaining() <= 0) {
                ShortAnswerGrading exhausted = createQuotaExhaustedGrading(
                        studentId, question, text, clientSessionKey);
                result = shortAnswerResult(exhausted, question, quota);
                shortAnswerGradingId = exhausted.getId();
            } else {
                result = gradeShortAnswer(studentId, question, text, clientSessionKey);
                shortAnswerGradingId = Long.valueOf(result.shortAnswerGradingId());
                quotaConsumed = true;
                quota = quota(studentId);
                result = withQuota(result, quota, true,
                        appealEligibleUntil(result.shortAnswerGradingId()), false);
            }
        } else {
            result = withQuota(gradeObjective(question, options, request.getAnswer()),
                    quota, false, null, false);
        }
        recordProgress(studentId, question.getId(), Boolean.TRUE.equals(result.isCorrect()));
        boolean attemptCreated = recordAttempt(studentId, clientSessionKey, question, result,
                shortAnswerGradingId);
        if (attemptCreated && "graded".equals(result.gradingStatus())) {
            updateWrongQuestion(studentId, question.getId(),
                    Boolean.TRUE.equals(result.isCorrect()), LocalDateTime.now(ZoneOffset.UTC));
        }
        saveDraftAnswer(ticket, question.getId(), request.getAnswer(), result);
        return result;
    }

    private PracticeGradeVO withQuota(PracticeGradeVO base, PracticeQuotaVO quota,
                                      boolean quotaConsumed, Instant appealEligibleUntil,
                                      boolean appealSubmitted) {
        return new PracticeGradeVO(
                base.questionId(), base.questionType(), base.gradingStatus(), base.isCorrect(),
                base.score(), base.fullScore(), base.passRatio(), base.correctAnswer(),
                base.analysis(), base.referenceAnswer(), base.aiComment(), base.hitPoints(),
                base.shortAnswerGradingId(), quotaConsumed, quota, appealEligibleUntil,
                appealSubmitted
        );
    }

    private ShortAnswerGrading createQuotaExhaustedGrading(Long studentId, Question question,
                                                           String text, String clientSessionKey) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        ShortAnswerGrading grading = new ShortAnswerGrading();
        grading.setStudentId(studentId);
        grading.setQuestionId(question.getId());
        grading.setClientSessionKey(clientSessionKey);
        grading.setAnswerText(text);
        grading.setScore(BigDecimal.ZERO);
        grading.setFullScore(nzScore(question.getFullScore()));
        grading.setPassRatio(nzScore(question.getPassRatio()));
        grading.setIsCorrect(0);
        grading.setGradingStatus("quota_exhausted");
        grading.setQuotaConsumed(0);
        grading.setQuotaDate(LocalDate.now(BUSINESS_ZONE));
        grading.setGradedAt(now);
        grading.setCreatedAt(now);
        grading.setUpdatedAt(now);
        gradingMapper.insert(grading);
        return grading;
    }

    private PracticeGradeVO shortAnswerResult(ShortAnswerGrading grading, Question question,
                                              PracticeQuotaVO quota) {
        boolean graded = "graded".equals(grading.getGradingStatus());
        Instant eligibleUntil = !graded || grading.getGradedAt() == null ? null
                : grading.getGradedAt().plusDays(APPEAL_WINDOW_DAYS).toInstant(ZoneOffset.UTC);
        boolean appealSubmitted = graded && appealMapper.selectCount(new LambdaQueryWrapper<Appeal>()
                .eq(Appeal::getShortAnswerGradingId, grading.getId())) > 0;
        return new PracticeGradeVO(
                String.valueOf(question.getId()),
                "short_answer",
                grading.getGradingStatus(),
                graded ? Integer.valueOf(1).equals(grading.getIsCorrect()) : null,
                nzScore(grading.getScore()),
                nzScore(grading.getFullScore()),
                nzScore(grading.getPassRatio()),
                null,
                question.getAnalysis(),
                question.getReferenceAnswer(),
                grading.getAiComment(),
                parseHitPoints(grading.getHitPoints()),
                String.valueOf(grading.getId()),
                Integer.valueOf(1).equals(grading.getQuotaConsumed()),
                quota,
                eligibleUntil,
                appealSubmitted
        );
    }

    private Instant appealEligibleUntil(String gradingId) {
        if (gradingId == null) {
            return null;
        }
        ShortAnswerGrading grading = gradingMapper.selectById(Long.valueOf(gradingId));
        return grading == null || grading.getGradedAt() == null ? null
                : grading.getGradedAt().plusDays(APPEAL_WINDOW_DAYS).toInstant(ZoneOffset.UTC);
    }

    private PracticeGradeVO gradeObjective(Question question, List<QuestionOption> options, Object answer) {
        List<QuestionOption> correctOptions = options.stream()
                .filter(option -> Integer.valueOf(1).equals(option.getIsCorrect()))
                .toList();
        Set<String> correctKeys = correctOptions.stream().map(QuestionOption::getOptionKey)
                .collect(Collectors.toSet());
        String type = question.getQuestionType();
        BigDecimal fullScore = nzScore(question.getFullScore());
        BigDecimal score = BigDecimal.ZERO;
        boolean correct = false;
        Object correctAnswer;

        if ("single_choice".equals(type)) {
            String selected = normalizeSingle(answer);
            correct = correctKeys.size() == 1 && correctKeys.contains(selected);
            score = correct ? fullScore : BigDecimal.ZERO;
            correctAnswer = correctKeys.stream().findFirst().orElse(null);
        } else if ("multiple_choice".equals(type)) {
            Set<String> selected = normalizeMultiple(answer);
            boolean hasWrong = selected.stream().anyMatch(key -> !correctKeys.contains(key));
            if (!hasWrong && !selected.isEmpty() && !correctKeys.isEmpty()) {
                score = fullScore.multiply(BigDecimal.valueOf(selected.size()))
                        .divide(BigDecimal.valueOf(correctKeys.size()), 2, RoundingMode.HALF_UP);
                correct = selected.equals(correctKeys);
            }
            correctAnswer = correctKeys.stream().sorted().toList();
        } else if ("true_false".equals(type)) {
            Boolean selected = normalizeBoolean(answer);
            Boolean correctValue = trueFalseValue(correctOptions);
            correct = selected != null && selected.equals(correctValue);
            score = correct ? fullScore : BigDecimal.ZERO;
            correctAnswer = correctValue;
        } else {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的题目类型");
        }
        return new PracticeGradeVO(
                String.valueOf(question.getId()),
                type,
                "graded",
                correct,
                score,
                fullScore,
                nzScore(question.getPassRatio()),
                correctAnswer,
                question.getAnalysis(),
                null,
                null,
                null,
                null,
                false,
                null,
                null,
                false
        );
    }

    private PracticeGradeVO gradeShortAnswer(Long studentId, Question question, String text,
                                             String clientSessionKey) {
        List<QuestionScoringPoint> points = scoringPointMapper.selectList(
                new LambdaQueryWrapper<QuestionScoringPoint>()
                        .eq(QuestionScoringPoint::getQuestionId, question.getId())
                        .orderByAsc(QuestionScoringPoint::getSortOrder));
        BigDecimal fullScore = nzScore(question.getFullScore());
        BigDecimal passRatio = nzScore(question.getPassRatio());
        double similarity = similarity(question.getReferenceAnswer(), text);
        BigDecimal score;
        List<PracticeHitPointVO> hitPoints = new ArrayList<>();

        List<QuestionScoringPoint> specificPoints = points.stream()
                .filter(point -> !isGenericPoint(point.getContent()))
                .toList();
        if (!specificPoints.isEmpty()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (QuestionScoringPoint point : points) {
                boolean hit = !isGenericPoint(point.getContent())
                        && containsKeywords(text, point.getContent());
                if (hit) {
                    sum = sum.add(nzScore(point.getScore()));
                }
                hitPoints.add(new PracticeHitPointVO(point.getContent(), point.getScore(), hit));
            }
            score = sum;
        } else {
            score = fullScore.multiply(BigDecimal.valueOf(similarity))
                    .setScale(2, RoundingMode.HALF_UP);
            for (QuestionScoringPoint point : points) {
                boolean hit = similarity >= 0.3;
                hitPoints.add(new PracticeHitPointVO(point.getContent(), point.getScore(), hit));
            }
        }
        if (score.compareTo(fullScore) > 0) {
            score = fullScore;
        }
        boolean isCorrect = score.compareTo(
                fullScore.multiply(passRatio).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)) >= 0;
        String aiComment = String.format(
                "本地模拟判分：根据参考答案覆盖度估算得分 %s / %s（覆盖度约 %d%%）。当前未接入大模型，后续接入后将提供更细致的语义评语。",
                score.stripTrailingZeros().toPlainString(),
                fullScore.stripTrailingZeros().toPlainString(),
                Math.round(similarity * 100));
        if (text.isEmpty()) {
            score = BigDecimal.ZERO;
            isCorrect = false;
            aiComment = "未作答，本题得 0 分。";
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        ShortAnswerGrading grading = new ShortAnswerGrading();
        grading.setStudentId(studentId);
        grading.setQuestionId(question.getId());
        grading.setClientSessionKey(clientSessionKey);
        grading.setAnswerText(text);
        grading.setScore(score);
        grading.setFullScore(fullScore);
        grading.setPassRatio(passRatio);
        grading.setIsCorrect(isCorrect ? 1 : 0);
        grading.setGradingStatus("graded");
        grading.setQuotaConsumed(1);
        grading.setAiComment(aiComment);
        grading.setHitPoints(toHitPointsJson(hitPoints));
        grading.setQuotaDate(LocalDate.now(BUSINESS_ZONE));
        grading.setGradedAt(now);
        grading.setCreatedAt(now);
        grading.setUpdatedAt(now);
        gradingMapper.insert(grading);

        return new PracticeGradeVO(
                String.valueOf(question.getId()),
                "short_answer",
                "graded",
                isCorrect,
                score,
                fullScore,
                passRatio,
                null,
                question.getAnalysis(),
                question.getReferenceAnswer(),
                aiComment,
                hitPoints,
                String.valueOf(grading.getId()),
                true,
                null,
                now.plusDays(APPEAL_WINDOW_DAYS).toInstant(ZoneOffset.UTC),
                false
        );
    }

    private void recordProgress(Long studentId, Long questionId, boolean isCorrect) {
        StudentPracticedQuestion record = practicedQuestionMapper.selectOne(
                new LambdaQueryWrapper<StudentPracticedQuestion>()
                        .eq(StudentPracticedQuestion::getStudentId, studentId)
                        .eq(StudentPracticedQuestion::getQuestionId, questionId));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (record == null) {
            StudentPracticedQuestion created = new StudentPracticedQuestion();
            created.setStudentId(studentId);
            created.setQuestionId(questionId);
            created.setPracticeCount(1);
            created.setLastIsCorrect(isCorrect ? 1 : 0);
            created.setFirstPracticedAt(now);
            created.setLastPracticedAt(now);
            created.setCreatedAt(now);
            created.setUpdatedAt(now);
            practicedQuestionMapper.insert(created);
            return;
        }
        practicedQuestionMapper.update(null,
                new UpdateWrapper<StudentPracticedQuestion>()
                        .eq("id", record.getId())
                        .set("practice_count", (record.getPracticeCount() == null ? 0 : record.getPracticeCount()) + 1)
                        .set("last_is_correct", isCorrect ? 1 : 0)
                        .set("last_practiced_at", now));
    }

    /**
     * 记录逐次有效作答，供能力中心统计；无效判分不进入能力统计。
     */
    private boolean hasAttempt(Long studentId, String clientSessionKey, Long questionId) {
        Long count = practiceAttemptMapper.selectCount(
                new LambdaQueryWrapper<StudentPracticeAttempt>()
                        .eq(StudentPracticeAttempt::getStudentId, studentId)
                        .eq(StudentPracticeAttempt::getClientSessionKey, clientSessionKey)
                        .eq(StudentPracticeAttempt::getQuestionId, questionId));
        return count != null && count > 0;
    }

    private boolean recordAttempt(Long studentId, String clientSessionKey, Question question,
                                  PracticeGradeVO result, Long shortAnswerGradingId) {
        if (question.getDimensionId() == null || !"graded".equals(result.gradingStatus())) {
            return false;
        }
        Long existing = practiceAttemptMapper.selectCount(
                new LambdaQueryWrapper<StudentPracticeAttempt>()
                        .eq(StudentPracticeAttempt::getStudentId, studentId)
                        .eq(StudentPracticeAttempt::getClientSessionKey, clientSessionKey)
                        .eq(StudentPracticeAttempt::getQuestionId, question.getId()));
        if (existing != null && existing > 0) {
            return false;
        }
        StudentPracticeAttempt attempt = new StudentPracticeAttempt();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        attempt.setStudentId(studentId);
        attempt.setClientSessionKey(clientSessionKey);
        attempt.setQuestionId(question.getId());
        attempt.setDimensionId(question.getDimensionId());
        attempt.setQuestionType(question.getQuestionType());
        attempt.setShortAnswerGradingId(shortAnswerGradingId);
        attempt.setScore(nzScore(result.score()));
        attempt.setFullScore(nzScore(result.fullScore()));
        attempt.setIsCorrect(Boolean.TRUE.equals(result.isCorrect()) ? 1 : 0);
        attempt.setGradingStatus(result.gradingStatus());
        attempt.setAnsweredAt(now);
        attempt.setCreatedAt(now);
        attempt.setUpdatedAt(now);
        practiceAttemptMapper.insert(attempt);
        return true;
    }

    @Transactional
    public PracticeSubmissionVO submit(Long studentId, PracticeSubmissionRequest request) {
        String clientSessionKey = request.getClientSessionKey().trim();
        PracticeSession existing = practiceSessionMapper.selectOne(
                new LambdaQueryWrapper<PracticeSession>()
                        .eq(PracticeSession::getClientSessionKey, clientSessionKey));
        if (existing != null) {
            if (!Objects.equals(existing.getStudentId(), studentId)) {
                throw new BizException(ErrorCode.PRACTICE_SESSION_KEY_CONFLICT);
            }
            return new PracticeSubmissionVO(toSummary(existing), true);
        }
        PracticeTicket ticket = loadTicket(request.getPracticeTicket());
        if (!Objects.equals(ticket.studentId(), studentId)) {
            throw new BizException(ErrorCode.PRACTICE_TICKET_INVALID);
        }
        if (ticket.expiresAt() != null && ticket.expiresAt().isBefore(Instant.now())) {
            throw new BizException(ErrorCode.PRACTICE_TICKET_EXPIRED);
        }
        if (ticket.clientSessionKey() != null && !ticket.clientSessionKey().isBlank()
                && !ticket.clientSessionKey().equals(clientSessionKey)) {
            throw new BizException(ErrorCode.PRACTICE_TICKET_INVALID);
        }
        Map<Long, PracticeSubmissionRequest.Answer> answerMap = new LinkedHashMap<>();
        for (PracticeSubmissionRequest.Answer answer : request.getAnswers()) {
            if (answer.getQuestionId() == null || answerMap.put(answer.getQuestionId(), answer) != null) {
                throw new BizException(ErrorCode.PRACTICE_ANSWER_INCOMPLETE);
            }
        }
        if (answerMap.size() != ticket.questionIds().size()
                || !answerMap.keySet().containsAll(ticket.questionIds())) {
            throw new BizException(ErrorCode.PRACTICE_ANSWER_INCOMPLETE);
        }

        Set<Long> questionIds = new HashSet<>(ticket.questionIds());
        Map<Long, Question> questions = questionMapper.selectBatchIds(questionIds).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        Map<Long, List<QuestionOption>> options = options(questionIds);
        Map<Long, List<QuestionScoringPoint>> scoringPoints = scoringPointMapper.selectList(
                        new LambdaQueryWrapper<QuestionScoringPoint>()
                                .in(QuestionScoringPoint::getQuestionId, questionIds)
                                .orderByAsc(QuestionScoringPoint::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(QuestionScoringPoint::getQuestionId));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime completedAt = request.getCompletedAt() == null ? now
                : LocalDateTime.ofInstant(request.getCompletedAt(), ZoneOffset.UTC);
        int duration = request.getDurationSeconds() == null
                ? 0 : Math.max(0, request.getDurationSeconds());
        LocalDateTime startedAt = request.getStartedAt() == null
                ? completedAt.minusSeconds(duration)
                : LocalDateTime.ofInstant(request.getStartedAt(), ZoneOffset.UTC);
        if (startedAt.isAfter(completedAt)) {
            startedAt = completedAt;
        }
        if (request.getDurationSeconds() == null) {
            duration = (int) Math.max(0, ChronoUnit.SECONDS.between(startedAt, completedAt));
        }

        int answered = 0;
        int correct = 0;
        int wrong = 0;
        int ungraded = 0;
        int unanswered = 0;
        BigDecimal scoreSum = BigDecimal.ZERO;
        BigDecimal maxScore = BigDecimal.ZERO;
        List<PracticeAnswer> answerRows = new ArrayList<>();
        for (int i = 0; i < ticket.questionIds().size(); i++) {
            Long questionId = ticket.questionIds().get(i);
            Question question = questions.get(questionId);
            if (question == null) {
                throw new BizException(ErrorCode.QUESTION_NOT_AVAILABLE);
            }
            PracticeSubmissionRequest.Answer input = answerMap.get(questionId);
            List<QuestionOption> questionOptions = options.getOrDefault(questionId, List.of());
            List<QuestionScoringPoint> points = scoringPoints.getOrDefault(questionId, List.of());
            BigDecimal fullScore = nzScore(question.getFullScore());
            maxScore = maxScore.add(fullScore);
            PracticeAnswer row = new PracticeAnswer();
            row.setQuestionId(questionId);
            row.setQuestionOrder(input.getQuestionOrder() == null ? i + 1 : input.getQuestionOrder());
            row.setQuestionType(question.getQuestionType());
            row.setDimensionId(question.getDimensionId());
            row.setFullScore(fullScore);
            row.setPassRatio(nzScore(question.getPassRatio()));
            row.setCreatedAt(now);
            row.setUpdatedAt(now);

            Object correctAnswer = null;
            if (input.getAnswer() == null) {
                row.setGradingStatus("unanswered");
                row.setScore(BigDecimal.ZERO);
                row.setStudentAnswer(null);
                unanswered++;
            } else if ("short_answer".equals(question.getQuestionType())) {
                if (input.getShortAnswerGradingId() == null) {
                    throw new BizException(ErrorCode.SHORT_ANSWER_GRADING_REQUIRED);
                }
                ShortAnswerGrading grading = gradingMapper.selectById(input.getShortAnswerGradingId());
                if (grading == null || !Objects.equals(grading.getStudentId(), studentId)
                        || !Objects.equals(grading.getQuestionId(), questionId)
                        || !Set.of("graded", "quota_exhausted", "failed")
                        .contains(grading.getGradingStatus())) {
                    throw new BizException(ErrorCode.SHORT_ANSWER_GRADING_REQUIRED);
                }
                row.setStudentAnswer(toJson(input.getAnswer()));
                row.setShortAnswerGradingId(grading.getId());
                row.setAiComment(grading.getAiComment());
                row.setHitPoints(grading.getHitPoints());
                row.setScore(nzScore(grading.getScore()));
                row.setAnsweredAt(input.getAnsweredAt() == null ? now
                        : LocalDateTime.ofInstant(input.getAnsweredAt(), ZoneOffset.UTC));
                if ("graded".equals(grading.getGradingStatus())) {
                    row.setGradingStatus("graded");
                    row.setIsCorrect(grading.getIsCorrect());
                    row.setGradedAt(now);
                    answered++;
                    if (Integer.valueOf(1).equals(grading.getIsCorrect())) {
                        correct++;
                    } else {
                        wrong++;
                    }
                    scoreSum = scoreSum.add(nzScore(grading.getScore()));
                } else {
                    row.setGradingStatus(grading.getGradingStatus());
                    answered++;
                    ungraded++;
                }
            } else {
                PracticeGradeVO graded = gradeObjective(question, questionOptions, input.getAnswer());
                correctAnswer = graded.correctAnswer();
                row.setStudentAnswer(toJson(input.getAnswer()));
                row.setGradingStatus("graded");
                row.setIsCorrect(graded.isCorrect() ? 1 : 0);
                row.setScore(nzScore(graded.score()));
                row.setAnsweredAt(input.getAnsweredAt() == null ? now
                        : LocalDateTime.ofInstant(input.getAnsweredAt(), ZoneOffset.UTC));
                row.setGradedAt(now);
                answered++;
                if (Boolean.TRUE.equals(graded.isCorrect())) {
                    correct++;
                } else {
                    wrong++;
                }
                scoreSum = scoreSum.add(nzScore(graded.score()));
            }
            if ("unanswered".equals(row.getGradingStatus())) {
                row.setAnsweredAt(null);
            }
            row.setQuestionSnapshot(snapshotJson(question, questionOptions, points, correctAnswer));
            answerRows.add(row);
            if ("graded".equals(row.getGradingStatus()) && !hasAttempt(
                    studentId, clientSessionKey, questionId)) {
                updateWrongQuestion(studentId, questionId,
                        Integer.valueOf(1).equals(row.getIsCorrect()), now);
            }
        }

        PracticeSession session = new PracticeSession();
        session.setStudentId(studentId);
        session.setClientSessionKey(clientSessionKey);
        session.setMode(ticket.mode());
        session.setSubjectId(ticket.subjectId());
        session.setStageId(ticket.stageId());
        session.setTotalQuestions(ticket.questionIds().size());
        session.setAnsweredCount(answered);
        session.setCorrectCount(correct);
        session.setWrongCount(wrong);
        session.setUngradedCount(ungraded);
        session.setUnansweredCount(unanswered);
        session.setScore(scoreSum);
        session.setMaxScore(maxScore);
        session.setStartedAt(startedAt);
        session.setCompletedAt(completedAt);
        session.setDurationSeconds(duration);
        practiceSessionMapper.insert(session);
        for (PracticeAnswer row : answerRows) {
            row.setPracticeSessionId(session.getId());
            practiceAnswerMapper.insert(row);
        }
        if (answered > 0) {
            StudentLearningEvent event = new StudentLearningEvent();
            event.setStudentId(studentId);
            event.setEventType("practice_completed");
            event.setRelatedId(session.getId());
            event.setOccurredAt(completedAt);
            learningEventMapper.insert(event);
        }
        if (ticket.draftKey() != null) {
            redis.delete(ticket.draftKey());
        }
        return new PracticeSubmissionVO(toSummary(session), false);
    }

    public PageResult<PracticeSessionSummaryVO> history(Long studentId, Long subjectId, Long stageId,
                                                        String dateFrom, String dateTo,
                                                        long page, long pageSize) {
        LambdaQueryWrapper<PracticeSession> wrapper = new LambdaQueryWrapper<PracticeSession>()
                .eq(PracticeSession::getStudentId, studentId);
        if (subjectId != null) {
            wrapper.eq(PracticeSession::getSubjectId, subjectId);
        }
        if (stageId != null) {
            wrapper.eq(PracticeSession::getStageId, stageId);
        }
        LocalDateTime from = parseDateStart(dateFrom);
        LocalDateTime to = parseDateEnd(dateTo);
        if (from != null) {
            wrapper.ge(PracticeSession::getCompletedAt, from);
        }
        if (to != null) {
            wrapper.lt(PracticeSession::getCompletedAt, to);
        }
        wrapper.orderByDesc(PracticeSession::getCompletedAt);
        Page<PracticeSession> result = practiceSessionMapper.selectPage(
                new Page<>(Math.max(1, page), Math.min(100, Math.max(1, pageSize))), wrapper);
        Set<Long> subjectIds = result.getRecords().stream().map(PracticeSession::getSubjectId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> stageIds = result.getRecords().stream().map(PracticeSession::getStageId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Subject> subjects = subjectIds.isEmpty() ? Map.of()
                : subjectMapper.selectBatchIds(subjectIds).stream()
                        .collect(Collectors.toMap(Subject::getId, Function.identity()));
        Map<Long, Stage> stages = stageIds.isEmpty() ? Map.of()
                : stageMapper.selectBatchIds(stageIds).stream()
                        .collect(Collectors.toMap(Stage::getId, Function.identity()));
        return PageResult.from(result, session -> toSummary(session, subjects, stages));
    }

    public PracticeSessionDetailVO detail(Long studentId, Long sessionId) {
        PracticeSession session = practiceSessionMapper.selectById(sessionId);
        if (session == null || !Objects.equals(session.getStudentId(), studentId)) {
            throw new BizException(ErrorCode.PRACTICE_SESSION_NOT_FOUND);
        }
        List<PracticeAnswer> answers = practiceAnswerMapper.selectList(
                new LambdaQueryWrapper<PracticeAnswer>()
                        .eq(PracticeAnswer::getPracticeSessionId, sessionId)
                        .orderByAsc(PracticeAnswer::getQuestionOrder));
        Set<Long> dimensionIds = answers.stream().map(PracticeAnswer::getDimensionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, AbilityDimension> dimensions = dimensions(dimensionIds);
        Set<Long> gradingIds = answers.stream().map(PracticeAnswer::getShortAnswerGradingId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Appeal> appeals = gradingIds.isEmpty() ? Map.of()
                : appealMapper.selectList(new LambdaQueryWrapper<Appeal>()
                        .in(Appeal::getShortAnswerGradingId, gradingIds))
                .stream()
                .collect(Collectors.toMap(Appeal::getShortAnswerGradingId, Function.identity(), (a, b) -> a));
        List<PracticeAnswerDetailVO> answerVOs = answers.stream()
                .map(answer -> toAnswerDetail(answer, dimensions, appeals))
                .toList();
        Map<Long, Long> wrongByDimension = new LinkedHashMap<>();
        for (PracticeAnswer answer : answers) {
            if (Integer.valueOf(0).equals(answer.getIsCorrect()) && answer.getDimensionId() != null) {
                wrongByDimension.merge(answer.getDimensionId(), 1L, Long::sum);
            }
        }
        List<PracticeWeakDimensionVO> weakDimensions = wrongByDimension.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                .map(entry -> {
                    AbilityDimension dimension = dimensions.get(entry.getKey());
                    return new PracticeWeakDimensionVO(
                            String.valueOf(entry.getKey()),
                            dimension == null ? null : dimension.getName(),
                            entry.getValue());
                })
                .toList();
        return new PracticeSessionDetailVO(toSummary(session), answerVOs, weakDimensions);
    }

    public PracticeAnswerDetailVO answerByGrading(Long studentId, Long gradingId) {
        PracticeAnswer answer = practiceAnswerMapper.selectOne(
                new LambdaQueryWrapper<PracticeAnswer>()
                        .eq(PracticeAnswer::getShortAnswerGradingId, gradingId)
                        .last("LIMIT 1"));
        if (answer == null || answer.getPracticeSessionId() == null) {
            return null;
        }
        PracticeSession session = practiceSessionMapper.selectById(answer.getPracticeSessionId());
        if (session == null || !Objects.equals(session.getStudentId(), studentId)) {
            return null;
        }
        Set<Long> dimensionIds = answer.getDimensionId() == null
                ? Set.of() : Set.of(answer.getDimensionId());
        Map<Long, AbilityDimension> dimensions = dimensions(dimensionIds);
        Map<Long, Appeal> appeals = answer.getShortAnswerGradingId() == null ? Map.of()
                : appealMapper.selectList(new LambdaQueryWrapper<Appeal>()
                        .eq(Appeal::getShortAnswerGradingId, answer.getShortAnswerGradingId()))
                .stream()
                .collect(Collectors.toMap(Appeal::getShortAnswerGradingId, Function.identity(), (a, b) -> a));
        return toAnswerDetail(answer, dimensions, appeals);
    }

    public PracticeAnswerDetailVO latestAnswer(Long studentId, Long questionId) {
        PracticeAnswer answer = practiceAnswerMapper.selectLatestByStudentAndQuestion(studentId, questionId);
        if (answer == null) {
            return null;
        }
        Set<Long> dimensionIds = answer.getDimensionId() == null
                ? Set.of() : Set.of(answer.getDimensionId());
        Map<Long, AbilityDimension> dimensions = dimensions(dimensionIds);
        Map<Long, Appeal> appeals = answer.getShortAnswerGradingId() == null ? Map.of()
                : appealMapper.selectList(new LambdaQueryWrapper<Appeal>()
                        .eq(Appeal::getShortAnswerGradingId, answer.getShortAnswerGradingId()))
                .stream()
                .collect(Collectors.toMap(Appeal::getShortAnswerGradingId, Function.identity(), (a, b) -> a));
        return toAnswerDetail(answer, dimensions, appeals);
    }

    private PracticeAnswerDetailVO toAnswerDetail(PracticeAnswer answer,
                                                  Map<Long, AbilityDimension> dimensions,
                                                  Map<Long, Appeal> appeals) {
        Map<String, Object> snapshot = parseObjectMap(answer.getQuestionSnapshot());
        List<PracticeQuestionOptionVO> options = new ArrayList<>();
        if (snapshot.get("options") instanceof List<?> rawOptions) {
            for (Object raw : rawOptions) {
                if (raw instanceof Map<?, ?> option) {
                    options.add(new PracticeQuestionOptionVO(
                            text(option.get("key")),
                            text(option.get("content")),
                            Boolean.TRUE.equals(option.get("correct"))));
                }
            }
        }
        AbilityDimension dimension = dimensions.get(answer.getDimensionId());
        Appeal appeal = answer.getShortAnswerGradingId() == null
                ? null : appeals.get(answer.getShortAnswerGradingId());
        return new PracticeAnswerDetailVO(
                String.valueOf(answer.getQuestionId()),
                answer.getQuestionOrder() == null ? 0 : answer.getQuestionOrder(),
                answer.getQuestionType(),
                idString(answer.getDimensionId()),
                dimension == null ? null : dimension.getName(),
                text(snapshot.get("stem")),
                options,
                snapshot.get("correct_answer"),
                text(snapshot.get("analysis")),
                text(snapshot.get("reference_answer")),
                parseJsonValue(answer.getStudentAnswer()),
                answer.getIsCorrect() == null ? null : Integer.valueOf(1).equals(answer.getIsCorrect()),
                answer.getScore(),
                answer.getFullScore(),
                answer.getPassRatio(),
                answer.getGradingStatus(),
                idString(answer.getShortAnswerGradingId()),
                answer.getAiComment(),
                parseHitPoints(answer.getHitPoints()),
                toInstant(answer.getAnsweredAt()),
                toInstant(answer.getGradedAt()),
                appeal == null ? null : new AppealBriefVO(
                        String.valueOf(appeal.getId()), appeal.getStatus())
        );
    }

    private void updateWrongQuestion(Long studentId, Long questionId, boolean correct, LocalDateTime now) {
        WrongQuestion existing = wrongQuestionMapper.selectOne(new LambdaQueryWrapper<WrongQuestion>()
                .eq(WrongQuestion::getStudentId, studentId)
                .eq(WrongQuestion::getQuestionId, questionId));
        if (correct) {
            if (existing == null || !"pending_review".equals(existing.getStatus())) {
                return;
            }
            int consecutive = (existing.getConsecutiveCorrectCount() == null
                    ? 0 : existing.getConsecutiveCorrectCount()) + 1;
            UpdateWrapper<WrongQuestion> update = new UpdateWrapper<WrongQuestion>()
                    .eq("id", existing.getId())
                    .set("consecutive_correct_count", consecutive)
                    .set("last_correct_at", now);
            if (consecutive >= 3) {
                update.set("status", "mastered").set("mastered_at", now);
            }
            wrongQuestionMapper.update(null, update);
            return;
        }
        if (existing == null) {
            WrongQuestion created = new WrongQuestion();
            created.setStudentId(studentId);
            created.setQuestionId(questionId);
            created.setStatus("pending_review");
            created.setWrongCount(1);
            created.setConsecutiveCorrectCount(0);
            created.setLastWrongAt(now);
            created.setCreatedAt(now);
            created.setUpdatedAt(now);
            wrongQuestionMapper.insert(created);
            return;
        }
        wrongQuestionMapper.update(null, new UpdateWrapper<WrongQuestion>()
                .eq("id", existing.getId())
                .set("status", "pending_review")
                .set("wrong_count", (existing.getWrongCount() == null ? 0 : existing.getWrongCount()) + 1)
                .set("consecutive_correct_count", 0)
                .set("last_wrong_at", now)
                .set("mastered_at", null)
                .set("removed_at", null));
    }

    private PracticeSessionSummaryVO toSummary(PracticeSession session) {
        Set<Long> subjectIds = session.getSubjectId() == null ? Set.of() : Set.of(session.getSubjectId());
        Set<Long> stageIds = session.getStageId() == null ? Set.of() : Set.of(session.getStageId());
        Map<Long, Subject> subjects = subjectIds.isEmpty() ? Map.of()
                : subjectMapper.selectBatchIds(subjectIds).stream()
                        .collect(Collectors.toMap(Subject::getId, Function.identity()));
        Map<Long, Stage> stages = stageIds.isEmpty() ? Map.of()
                : stageMapper.selectBatchIds(stageIds).stream()
                        .collect(Collectors.toMap(Stage::getId, Function.identity()));
        return toSummary(session, subjects, stages);
    }

    private PracticeSessionSummaryVO toSummary(PracticeSession session, Map<Long, Subject> subjects,
                                                Map<Long, Stage> stages) {
        Subject subject = session.getSubjectId() == null ? null : subjects.get(session.getSubjectId());
        Stage stage = session.getStageId() == null ? null : stages.get(session.getStageId());
        return new PracticeSessionSummaryVO(
                String.valueOf(session.getId()),
                idString(session.getSubjectId()),
                subject == null ? null : subject.getName(),
                idString(session.getStageId()),
                stage == null ? null : stage.getName(),
                session.getMode(),
                session.getTotalQuestions() == null ? 0 : session.getTotalQuestions(),
                session.getAnsweredCount() == null ? 0 : session.getAnsweredCount(),
                session.getCorrectCount() == null ? 0 : session.getCorrectCount(),
                session.getWrongCount() == null ? 0 : session.getWrongCount(),
                session.getUngradedCount() == null ? 0 : session.getUngradedCount(),
                session.getUnansweredCount() == null ? 0 : session.getUnansweredCount(),
                session.getScore(),
                session.getMaxScore(),
                toInstant(session.getStartedAt()),
                toInstant(session.getCompletedAt()),
                session.getDurationSeconds() == null ? 0 : session.getDurationSeconds()
        );
    }

    private String snapshotJson(Question question, List<QuestionOption> options,
                                List<QuestionScoringPoint> points, Object correctAnswer) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("question_type", question.getQuestionType());
        snapshot.put("dimension_id", idString(question.getDimensionId()));
        snapshot.put("stem", question.getStem());
        snapshot.put("analysis", question.getAnalysis());
        snapshot.put("reference_answer", question.getReferenceAnswer());
        snapshot.put("full_score", question.getFullScore());
        snapshot.put("pass_ratio", question.getPassRatio());
        snapshot.put("correct_answer", correctAnswer);
        snapshot.put("options", options.stream().map(option -> {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("key", option.getOptionKey());
            value.put("content", option.getContent());
            value.put("correct", Integer.valueOf(1).equals(option.getIsCorrect()));
            return value;
        }).toList());
        snapshot.put("scoring_points", points.stream().map(point -> {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("content", point.getContent());
            value.put("score", point.getScore());
            return value;
        }).toList());
        return toJson(snapshot);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return null;
        }
    }

    private Object parseJsonValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(value, Object.class);
        } catch (Exception e) {
            return value;
        }
    }

    private Map<String, Object> parseObjectMap(String value) {
        if (value == null || value.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> map = objectMapper.readValue(value,
                    objectMapper.getTypeFactory().constructMapType(Map.class, String.class, Object.class));
            return map == null ? Map.of() : map;
        } catch (Exception e) {
            return Map.of();
        }
    }

    private List<PracticeHitPointVO> parseHitPoints(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        try {
            List<?> raw = objectMapper.readValue(value, List.class);
            List<PracticeHitPointVO> result = new ArrayList<>();
            for (Object item : raw) {
                if (item instanceof Map<?, ?> map) {
                    result.add(new PracticeHitPointVO(
                            text(map.get("content")),
                            decimalValue(map.get("score")),
                            Boolean.TRUE.equals(map.get("hit"))));
                }
            }
            return result;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static BigDecimal decimalValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static long value(Long value) {
        return value == null ? 0L : value;
    }

    private static LocalDateTime parseDateStart(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim()).atStartOfDay(BUSINESS_ZONE)
                    .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (Exception e) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "date_from 格式应为 YYYY-MM-DD");
        }
    }

    private static LocalDateTime parseDateEnd(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim()).plusDays(1).atStartOfDay(BUSINESS_ZONE)
                    .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (Exception e) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "date_to 格式应为 YYYY-MM-DD");
        }
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }

    private PracticeTicket loadTicket(String ticketValue) {
        if (ticketValue == null || ticketValue.isBlank()) {
            throw new BizException(ErrorCode.PRACTICE_TICKET_INVALID);
        }
        String json = redis.opsForValue().get(TICKET_KEY_PREFIX + ticketValue);
        if (json == null) {
            throw new BizException(ErrorCode.PRACTICE_TICKET_INVALID);
        }
        try {
            return objectMapper.readValue(json, PracticeTicket.class);
        } catch (Exception e) {
            throw new BizException(ErrorCode.PRACTICE_TICKET_INVALID);
        }
    }

    private Map<Long, List<QuestionOption>> options(Set<Long> questionIds) {
        if (questionIds.isEmpty()) {
            return Map.of();
        }
        return optionMapper.selectList(new LambdaQueryWrapper<QuestionOption>()
                        .in(QuestionOption::getQuestionId, questionIds)
                        .orderByAsc(QuestionOption::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(QuestionOption::getQuestionId));
    }

    private Map<Long, AbilityDimension> dimensions(Set<Long> dimensionIds) {
        if (dimensionIds.isEmpty()) {
            return Map.of();
        }
        return dimensionMapper.selectBatchIds(dimensionIds).stream()
                .collect(Collectors.toMap(AbilityDimension::getId, Function.identity()));
    }

    private static List<StudentQuestionOptionVO> optionVOs(List<QuestionOption> options) {
        return options.stream()
                .map(option -> new StudentQuestionOptionVO(option.getOptionKey(), option.getContent()))
                .toList();
    }

    private static String normalizeSingle(Object answer) {
        if (answer == null) {
            return "";
        }
        if (answer instanceof List<?> list) {
            return list.isEmpty() ? "" : String.valueOf(list.get(0)).trim().toUpperCase();
        }
        return String.valueOf(answer).trim().toUpperCase();
    }

    private static Set<String> normalizeMultiple(Object answer) {
        Set<String> result = new HashSet<>();
        if (answer instanceof List<?> list) {
            for (Object item : list) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    result.add(String.valueOf(item).trim().toUpperCase());
                }
            }
        } else if (answer != null) {
            for (String item : String.valueOf(answer).split("[,，]")) {
                if (!item.isBlank()) {
                    result.add(item.trim().toUpperCase());
                }
            }
        }
        return result;
    }

    private static Boolean normalizeBoolean(Object answer) {
        if (answer instanceof Boolean value) {
            return value;
        }
        if (answer instanceof String text) {
            if ("true".equalsIgnoreCase(text) || "正确".equals(text) || "对".equals(text)) {
                return true;
            }
            if ("false".equalsIgnoreCase(text) || "错误".equals(text) || "错".equals(text)) {
                return false;
            }
        }
        return null;
    }

    private static Boolean trueFalseValue(List<QuestionOption> correctOptions) {
        if (correctOptions.isEmpty()) {
            return null;
        }
        QuestionOption option = correctOptions.get(0);
        String content = option.getContent() == null ? "" : option.getContent();
        if (content.contains("错") || content.contains("否")) {
            return false;
        }
        if (content.contains("正确") || content.contains("对") || content.contains("是")) {
            return true;
        }
        return "A".equalsIgnoreCase(option.getOptionKey());
    }

    private static boolean isGenericPoint(String content) {
        if (content == null || content.isBlank()) {
            return true;
        }
        String value = content.trim();
        return value.length() <= 4 || value.contains("参考要点") || value.contains("要点");
    }

    private static boolean containsKeywords(String answer, String pointContent) {
        if (answer == null || answer.isBlank() || pointContent == null) {
            return false;
        }
        String normalizedAnswer = normalize(answer);
        for (String keyword : pointContent.split("[，,。；;、\\s]+")) {
            String value = normalize(keyword);
            if (value.length() >= 2 && normalizedAnswer.contains(value)) {
                return true;
            }
        }
        return false;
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

    private String toHitPointsJson(List<PracticeHitPointVO> hitPoints) {
        try {
            List<Map<String, Object>> values = hitPoints.stream().map(point -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("content", point.content());
                map.put("score", point.score());
                map.put("hit", point.hit());
                return map;
            }).toList();
            return objectMapper.writeValueAsString(values);
        } catch (Exception e) {
            return "[]";
        }
    }

    private static BigDecimal nzScore(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String idString(Long value) {
        return value == null ? null : String.valueOf(value);
    }
}
