package com.yunshu.zhixue.module.admin.service;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.QuestionImportRow;
import com.yunshu.zhixue.module.admin.dto.QuestionOptionRequest;
import com.yunshu.zhixue.module.admin.dto.QuestionOfflineRequest;
import com.yunshu.zhixue.module.admin.dto.QuestionRequest;
import com.yunshu.zhixue.module.admin.dto.QuestionReviewRequest;
import com.yunshu.zhixue.module.admin.dto.QuestionScoringPointRequest;
import com.yunshu.zhixue.module.admin.entity.QuestionOption;
import com.yunshu.zhixue.module.admin.entity.QuestionScoringPoint;
import com.yunshu.zhixue.module.admin.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.module.admin.mapper.QuestionScoringPointMapper;
import com.yunshu.zhixue.module.admin.vo.ImportRowError;
import com.yunshu.zhixue.module.admin.vo.QuestionDetailVO;
import com.yunshu.zhixue.module.admin.vo.QuestionImportResult;
import com.yunshu.zhixue.module.admin.vo.QuestionOptionVO;
import com.yunshu.zhixue.module.admin.vo.QuestionScoringPointVO;
import com.yunshu.zhixue.module.admin.vo.QuestionSummaryVO;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.Question;
import com.yunshu.zhixue.module.publicapi.entity.Stage;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.StageMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.security.AuthContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 刷题题库管理（A05）：题目 CRUD、审核状态机、选项/采分点与 Excel 导入。
 */
@Service
@RequiredArgsConstructor
public class QuestionService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final int MAX_IMPORT_ROWS = 500;
    private static final BigDecimal DEFAULT_FULL_SCORE = new BigDecimal("10.00");
    private static final BigDecimal DEFAULT_PASS_RATIO = new BigDecimal("60.00");

    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;
    private final QuestionScoringPointMapper questionScoringPointMapper;
    private final StageMapper stageMapper;
    private final SubjectMapper subjectMapper;
    private final AbilityDimensionMapper dimensionMapper;
    private final OperationLogService operationLogService;

    public PageResult<QuestionSummaryVO> list(String status, Long subjectId, Long stageId, Long dimensionId,
                                              String questionType, String difficulty, String keyword,
                                              long page, long pageSize) {
        LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<>();
        if (hasText(status)) {
            wrapper.eq(Question::getStatus, status.trim());
        }
        if (stageId != null) {
            wrapper.eq(Question::getStageId, stageId);
        }
        if (dimensionId != null) {
            wrapper.eq(Question::getDimensionId, dimensionId);
        }
        if (hasText(questionType)) {
            wrapper.eq(Question::getQuestionType, questionType.trim());
        }
        if (hasText(difficulty)) {
            wrapper.eq(Question::getDifficulty, difficulty.trim());
        }
        if (subjectId != null) {
            wrapper.apply("EXISTS (SELECT 1 FROM stages s WHERE s.id = questions.stage_id AND s.subject_id = {0})",
                    subjectId);
        }
        if (hasText(keyword)) {
            wrapper.like(Question::getStem, keyword.trim());
        }
        wrapper.orderByDesc(Question::getCreatedAt);
        Page<Question> result = questionMapper.selectPage(new Page<>(page, pageSize), wrapper);

        Set<Long> stageIds = result.getRecords().stream().map(Question::getStageId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Stage> stages = stageIds.isEmpty() ? Map.of()
                : stageMapper.selectBatchIds(stageIds).stream()
                        .collect(Collectors.toMap(Stage::getId, Function.identity()));
        Set<Long> subjectIds = stages.values().stream().map(Stage::getSubjectId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Subject> subjects = subjectIds.isEmpty() ? Map.of()
                : subjectMapper.selectBatchIds(subjectIds).stream()
                        .collect(Collectors.toMap(Subject::getId, Function.identity()));
        Set<Long> dimensionIds = result.getRecords().stream().map(Question::getDimensionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, AbilityDimension> dimensions = dimensionIds.isEmpty() ? Map.of()
                : dimensionMapper.selectBatchIds(dimensionIds).stream()
                        .collect(Collectors.toMap(AbilityDimension::getId, Function.identity()));
        return PageResult.from(result, question -> toSummary(question, stages, subjects, dimensions));
    }

    public QuestionDetailVO detail(Long questionId) {
        return toDetail(requireQuestion(questionId));
    }

    @Transactional
    public QuestionDetailVO create(QuestionRequest request, HttpServletRequest servletRequest) {
        requireStage(request.getStageId());
        requireDimension(request.getDimensionId());
        validateQuestionRequest(request);
        Question question = new Question();
        applyQuestion(question, request);
        question.setStatus("pending_review");
        question.setCreatedBy(AuthContext.currentId());
        questionMapper.insert(question);
        saveOptions(question.getId(), request.getOptions(), request.getQuestionType());
        saveScoringPoints(question.getId(), request.getScoringPoints(), request.getQuestionType());

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("question_id", String.valueOf(question.getId()));
        detail.put("stage_id", String.valueOf(request.getStageId()));
        detail.put("question_type", normalizeType(request.getQuestionType()));
        detail.put("status", "pending_review");
        operationLogService.record("question.create", "question", String.valueOf(question.getId()),
                "success", detail, servletRequest);
        return toDetail(requireQuestion(question.getId()));
    }

    @Transactional
    public QuestionDetailVO update(Long questionId, QuestionRequest request, HttpServletRequest servletRequest) {
        Question question = requireQuestion(questionId);
        if ("published".equals(question.getStatus())) {
            throw new BizException(ErrorCode.QUESTION_PUBLISHED_EDIT_CONFLICT);
        }
        requireStage(request.getStageId());
        requireDimension(request.getDimensionId());
        validateQuestionRequest(request);
        String beforeStatus = question.getStatus();
        String beforeType = question.getQuestionType();

        questionMapper.update(null, new UpdateWrapper<Question>()
                .eq("id", questionId)
                .set("stage_id", request.getStageId())
                .set("question_type", normalizeType(request.getQuestionType()))
                .set("difficulty", normalizeDifficulty(request.getDifficulty()))
                .set("dimension_id", request.getDimensionId())
                .set("stem", request.getStem().trim())
                .set("analysis", trimToNull(request.getAnalysis()))
                .set("reference_answer", trimToNull(request.getReferenceAnswer()))
                .set("full_score", request.getFullScore())
                .set("pass_ratio", request.getPassRatio())
                .set("status", "pending_review")
                .set("review_remark", null)
                .set("reviewed_by", null)
                .set("reviewed_at", null)
                .set("published_at", null));

        questionOptionMapper.delete(new LambdaQueryWrapper<QuestionOption>()
                .eq(QuestionOption::getQuestionId, questionId));
        questionScoringPointMapper.delete(new LambdaQueryWrapper<QuestionScoringPoint>()
                .eq(QuestionScoringPoint::getQuestionId, questionId));
        saveOptions(questionId, request.getOptions(), request.getQuestionType());
        saveScoringPoints(questionId, request.getScoringPoints(), request.getQuestionType());

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("question_id", String.valueOf(questionId));
        detail.put("before_status", beforeStatus);
        detail.put("after_status", "pending_review");
        detail.put("before_type", beforeType);
        detail.put("after_type", normalizeType(request.getQuestionType()));
        operationLogService.record("question.update", "question", String.valueOf(questionId),
                "success", detail, servletRequest);
        if ("rejected".equals(beforeStatus) || "offline".equals(beforeStatus)) {
            operationLogService.record("question.resubmit", "question", String.valueOf(questionId),
                    "success", Map.of("question_id", String.valueOf(questionId)), servletRequest);
        }
        return toDetail(requireQuestion(questionId));
    }

    @Transactional
    public QuestionDetailVO review(Long questionId, QuestionReviewRequest request,
                                   HttpServletRequest servletRequest) {
        Question question = requireQuestion(questionId);
        if (!"pending_review".equals(question.getStatus())) {
            throw new BizException(ErrorCode.QUESTION_STATUS_CONFLICT);
        }
        String decision = request.getDecision() == null ? "" : request.getDecision().trim();
        if (!"approved".equals(decision) && !"rejected".equals(decision)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "decision 只能为 approved 或 rejected");
        }
        if ("rejected".equals(decision) && !hasText(request.getRemark())) {
            throw new BizException(ErrorCode.REVIEW_REMARK_REQUIRED);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        boolean approved = "approved".equals(decision);
        questionMapper.update(null, new UpdateWrapper<Question>()
                .eq("id", questionId)
                .set("status", approved ? "published" : "rejected")
                .set("review_remark", trimToNull(request.getRemark()))
                .set("reviewed_by", AuthContext.currentId())
                .set("reviewed_at", now)
                .set("published_at", approved ? now : null));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("question_id", String.valueOf(questionId));
        detail.put("decision", decision);
        detail.put("remark", trimToNull(request.getRemark()));
        operationLogService.record("question.review", "question", String.valueOf(questionId),
                "success", detail, servletRequest);
        return toDetail(requireQuestion(questionId));
    }

    @Transactional
    public QuestionDetailVO offline(Long questionId, QuestionOfflineRequest request,
                                    HttpServletRequest servletRequest) {
        Question question = requireQuestion(questionId);
        if (!"published".equals(question.getStatus())) {
            throw new BizException(ErrorCode.QUESTION_STATUS_CONFLICT);
        }
        questionMapper.update(null, new UpdateWrapper<Question>()
                .eq("id", questionId)
                .set("status", "offline")
                .set("review_remark", trimToNull(request == null ? null : request.getRemark())));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("question_id", String.valueOf(questionId));
        detail.put("remark", trimToNull(request == null ? null : request.getRemark()));
        operationLogService.record("question.offline", "question", String.valueOf(questionId),
                "success", detail, servletRequest);
        return toDetail(requireQuestion(questionId));
    }

    @Transactional
    public QuestionDetailVO resubmit(Long questionId, HttpServletRequest servletRequest) {
        Question question = requireQuestion(questionId);
        if (!"rejected".equals(question.getStatus()) && !"offline".equals(question.getStatus())) {
            throw new BizException(ErrorCode.QUESTION_STATUS_CONFLICT);
        }
        questionMapper.update(null, new UpdateWrapper<Question>()
                .eq("id", questionId)
                .set("status", "pending_review")
                .set("review_remark", null)
                .set("reviewed_by", null)
                .set("reviewed_at", null)
                .set("published_at", null));
        operationLogService.record("question.resubmit", "question", String.valueOf(questionId),
                "success", Map.of("question_id", String.valueOf(questionId)), servletRequest);
        return toDetail(requireQuestion(questionId));
    }

    @Transactional
    public QuestionImportResult importQuestions(MultipartFile file, HttpServletRequest servletRequest) {
        validateImportFile(file);
        List<QuestionImportRow> rows;
        try (InputStream inputStream = file.getInputStream()) {
            rows = EasyExcel.read(inputStream).head(QuestionImportRow.class).sheet().doReadSync();
        } catch (Exception e) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "无法解析 Excel 文件，请使用模板格式");
        }
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "文件内容为空");
        }
        if (rows.size() > MAX_IMPORT_ROWS) {
            throw new BizException(ErrorCode.IMPORT_ROW_LIMIT_EXCEEDED);
        }

        Map<String, Subject> subjectsByName = subjectMapper.selectList(null).stream()
                .collect(Collectors.toMap(subject -> subject.getName().trim(),
                        Function.identity(), (a, b) -> a));
        Map<String, AbilityDimension> dimensionsByName = dimensionMapper.selectList(null).stream()
                .collect(Collectors.toMap(dimension -> dimension.getName().trim(),
                        Function.identity(), (a, b) -> a));
        Map<String, Stage> stagesByKey = stageMapper.selectList(null).stream()
                .collect(Collectors.toMap(stage -> stage.getSubjectId() + "|" + stage.getName().trim(),
                        Function.identity(), (a, b) -> a));

        List<ImportRowError> errors = new ArrayList<>();
        List<PendingQuestion> pendingQuestions = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            int rowNum = i + 2;
            QuestionImportRow row = rows.get(i);
            try {
                pendingQuestions.add(parseImportRow(row, rowNum, subjectsByName, dimensionsByName, stagesByKey));
            } catch (BizException e) {
                errors.add(new ImportRowError(rowNum, e.getMessage()));
            }
        }
        if (!errors.isEmpty()) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("total_rows", rows.size());
            details.put("success_count", 0);
            details.put("failure_count", errors.size());
            details.put("errors", errors);
            throw new BizException(ErrorCode.IMPORT_VALIDATION_FAILED,
                    "导入校验失败，共 " + errors.size() + " 行有误", details);
        }

        List<String> createdIds = new ArrayList<>();
        for (PendingQuestion pending : pendingQuestions) {
            questionMapper.insert(pending.question());
            saveOptions(pending.question().getId(), pending.options(), pending.question().getQuestionType());
            saveScoringPoints(pending.question().getId(), pending.scoringPoints(), pending.question().getQuestionType());
            createdIds.add(String.valueOf(pending.question().getId()));
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("total_rows", rows.size());
        detail.put("success_count", pendingQuestions.size());
        operationLogService.record("question.import", "question", null, "success", detail, servletRequest);
        return new QuestionImportResult(rows.size(), pendingQuestions.size(), 0, List.of(), createdIds);
    }

    public void writeTemplate(HttpServletResponse response) {
        List<List<String>> head = List.of(
                List.of("题型"), List.of("所属学科"), List.of("所属阶段"), List.of("难度"),
                List.of("能力维度"), List.of("题干"), List.of("选项A"), List.of("选项B"),
                List.of("选项C"), List.of("选项D"), List.of("选项E"), List.of("选项F"),
                List.of("正确答案"), List.of("解析"), List.of("参考答案"),
                List.of("采分点（内容:分值，分号分隔）"), List.of("本题及格线"));
        List<List<String>> rows = List.of(
                List.of("单选", "AI 应用与智能体开发", "JavaSE基础", "简单", "基础概念",
                        "示例单选题干", "选项A", "选项B", "选项C", "选项D", "", "", "A",
                        "示例解析", "", "", "60"),
                List.of("简答", "AI 应用与智能体开发", "JavaSE基础", "中等", "技术深度",
                        "示例简答题干", "", "", "", "", "", "", "", "示例解析", "示例参考答案",
                        "要点一:5;要点二:5", "60"));
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment;filename=question_import_template.xlsx");
        try {
            EasyExcel.write(response.getOutputStream()).head(head).sheet("题目导入").doWrite(rows);
        } catch (Exception e) {
            throw new BizException(ErrorCode.EXPORT_FILE_GENERATION_FAILED, "模板生成失败");
        }
    }

    private PendingQuestion parseImportRow(QuestionImportRow row, int rowNum,
                                           Map<String, Subject> subjectsByName,
                                           Map<String, AbilityDimension> dimensionsByName,
                                           Map<String, Stage> stagesByKey) {
        String type = normalizeType(row.getQuestionType());
        if (type == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "题型不合法");
        }
        String difficulty = normalizeDifficulty(row.getDifficulty());
        if (difficulty == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "难度不合法");
        }
        String subjectName = trimToNull(row.getSubjectName());
        Subject subject = subjectName == null ? null : subjectsByName.get(subjectName);
        if (subject == null) {
            throw new BizException(ErrorCode.SUBJECT_NOT_FOUND, "所属学科不存在");
        }
        String stageName = trimToNull(row.getStageName());
        Stage stage = stageName == null ? null : stagesByKey.get(subject.getId() + "|" + stageName);
        if (stage == null) {
            throw new BizException(ErrorCode.STAGE_NOT_FOUND, "所属阶段不存在：" + (stageName == null ? "（空）" : stageName));
        }
        String dimensionName = trimToNull(row.getDimensionName());
        AbilityDimension dimension = dimensionName == null ? null : dimensionsByName.get(dimensionName);
        if (dimension == null) {
            throw new BizException(ErrorCode.DIMENSION_NOT_FOUND, "能力维度不存在：" + (dimensionName == null ? "（空）" : dimensionName));
        }
        String stem = trimToNull(row.getStem());
        if (stem == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "题干不能为空");
        }
        String analysis = trimToNull(row.getAnalysis());
        BigDecimal passRatio = parsePassRatio(row.getPassRatio());
        if (passRatio == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "本题及格线不合法");
        }

        List<QuestionOptionRequest> options = new ArrayList<>();
        List<QuestionScoringPointRequest> points = new ArrayList<>();
        String referenceAnswer = trimToNull(row.getReferenceAnswer());
        BigDecimal fullScore;
        if ("short_answer".equals(type)) {
            if (referenceAnswer == null) {
                referenceAnswer = trimToNull(row.getCorrectAnswer());
            }
            if (referenceAnswer == null) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "简答题必须填写参考答案");
            }
            points = parseScoringPoints(row.getScoringPoints());
            if (points.isEmpty()) {
                throw new BizException(ErrorCode.SCORING_POINTS_INVALID, "简答题必须配置采分点");
            }
            BigDecimal sum = BigDecimal.ZERO;
            for (QuestionScoringPointRequest point : points) {
                if (!hasText(point.getContent()) || point.getScore() == null
                        || point.getScore().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BizException(ErrorCode.SCORING_POINTS_INVALID, "采分点内容或分值不合法");
                }
                sum = sum.add(point.getScore());
            }
            fullScore = sum;
        } else {
            String[] optionValues = {
                    row.getOptionA(), row.getOptionB(), row.getOptionC(),
                    row.getOptionD(), row.getOptionE(), row.getOptionF()
            };
            for (int i = 0; i < optionValues.length; i++) {
                String content = trimToNull(optionValues[i]);
                if (content != null) {
                    QuestionOptionRequest option = new QuestionOptionRequest();
                    option.setOptionKey(String.valueOf((char) ('A' + i)));
                    option.setContent(content);
                    option.setIsCorrect(false);
                    options.add(option);
                }
            }
            applyCorrectAnswer(options, row.getCorrectAnswer());
            validateOptions(type, options);
            fullScore = DEFAULT_FULL_SCORE;
        }

        Question question = new Question();
        question.setStageId(stage.getId());
        question.setQuestionType(type);
        question.setDifficulty(difficulty);
        question.setDimensionId(dimension.getId());
        question.setStem(stem);
        question.setAnalysis(analysis);
        question.setReferenceAnswer(referenceAnswer);
        question.setFullScore(fullScore);
        question.setPassRatio(passRatio);
        question.setStatus("pending_review");
        question.setCreatedBy(AuthContext.currentId());
        return new PendingQuestion(question, options, points);
    }

    private void applyCorrectAnswer(List<QuestionOptionRequest> options, String correctAnswer) {
        if (!hasText(correctAnswer)) {
            throw new BizException(ErrorCode.QUESTION_OPTIONS_INVALID, "正确答案不能为空");
        }
        Set<String> letters = Arrays.stream(correctAnswer.split("[,，]"))
                .map(String::trim).filter(value -> !value.isEmpty())
                .map(value -> value.toUpperCase(Locale.ROOT))
                .collect(Collectors.toCollection(HashSet::new));
        if (letters.isEmpty()) {
            throw new BizException(ErrorCode.QUESTION_OPTIONS_INVALID, "正确答案不能为空");
        }
        boolean found = false;
        for (QuestionOptionRequest option : options) {
            if (letters.contains(option.getOptionKey())) {
                option.setIsCorrect(true);
                found = true;
            }
        }
        if (!found) {
            throw new BizException(ErrorCode.QUESTION_OPTIONS_INVALID, "正确答案与选项不匹配");
        }
    }

    private List<QuestionScoringPointRequest> parseScoringPoints(String raw) {
        List<QuestionScoringPointRequest> points = new ArrayList<>();
        if (!hasText(raw)) {
            return points;
        }
        for (String segment : raw.split("[;；]")) {
            String value = segment.trim();
            if (value.isEmpty()) {
                continue;
            }
            int index = value.indexOf(':') >= 0 ? value.indexOf(':') : value.indexOf('：');
            if (index <= 0 || index >= value.length() - 1) {
                throw new BizException(ErrorCode.SCORING_POINTS_INVALID, "采分点格式应为 内容:分值");
            }
            String content = value.substring(0, index).trim();
            String scoreText = value.substring(index + 1).trim();
            BigDecimal score;
            try {
                score = new BigDecimal(scoreText);
            } catch (NumberFormatException e) {
                throw new BizException(ErrorCode.SCORING_POINTS_INVALID, "采分点分值不合法");
            }
            QuestionScoringPointRequest point = new QuestionScoringPointRequest();
            point.setContent(content);
            point.setScore(score);
            points.add(point);
        }
        return points;
    }

    private BigDecimal parsePassRatio(String raw) {
        if (!hasText(raw)) {
            return DEFAULT_PASS_RATIO;
        }
        try {
            BigDecimal value = new BigDecimal(raw.trim());
            if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(new BigDecimal("100")) > 0) {
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void validateQuestionRequest(QuestionRequest request) {
        String type = normalizeType(request.getQuestionType());
        if (type == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "题型不合法");
        }
        if (normalizeDifficulty(request.getDifficulty()) == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "难度不合法");
        }
        if (request.getFullScore() == null || request.getFullScore().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "满分必须大于 0");
        }
        if (request.getPassRatio() == null
                || request.getPassRatio().compareTo(BigDecimal.ZERO) < 0
                || request.getPassRatio().compareTo(new BigDecimal("100")) > 0) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "及格线必须在 0—100 之间");
        }
        if ("short_answer".equals(type)) {
            if (!hasText(request.getReferenceAnswer())) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "简答题必须填写参考答案");
            }
            List<QuestionScoringPointRequest> points = request.getScoringPoints();
            if (points == null || points.isEmpty()) {
                throw new BizException(ErrorCode.SCORING_POINTS_INVALID, "简答题必须配置采分点");
            }
            BigDecimal sum = BigDecimal.ZERO;
            for (QuestionScoringPointRequest point : points) {
                if (point == null || !hasText(point.getContent()) || point.getScore() == null
                        || point.getScore().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BizException(ErrorCode.SCORING_POINTS_INVALID, "采分点内容或分值不合法");
                }
                sum = sum.add(point.getScore());
            }
            if (sum.compareTo(request.getFullScore()) != 0) {
                throw new BizException(ErrorCode.SCORING_POINTS_INVALID, "采分点分值之和必须等于满分");
            }
        } else {
            validateOptions(type, request.getOptions());
        }
    }

    private void validateOptions(String type, List<QuestionOptionRequest> options) {
        if (options == null || options.size() < 2) {
            throw new BizException(ErrorCode.QUESTION_OPTIONS_INVALID, "至少需要 2 个选项");
        }
        if (options.size() > 6) {
            throw new BizException(ErrorCode.QUESTION_OPTIONS_INVALID, "最多支持 6 个选项");
        }
        int correct = 0;
        for (QuestionOptionRequest option : options) {
            if (option == null || !hasText(option.getContent())) {
                throw new BizException(ErrorCode.QUESTION_OPTIONS_INVALID, "选项内容不能为空");
            }
            if (Boolean.TRUE.equals(option.getIsCorrect())) {
                correct++;
            }
        }
        if ("single_choice".equals(type) && correct != 1) {
            throw new BizException(ErrorCode.QUESTION_OPTIONS_INVALID, "单选题必须恰好 1 个正确选项");
        }
        if ("multiple_choice".equals(type) && correct < 1) {
            throw new BizException(ErrorCode.QUESTION_OPTIONS_INVALID, "多选题至少需要 1 个正确选项");
        }
        if ("true_false".equals(type)) {
            if (options.size() != 2 || correct != 1) {
                throw new BizException(ErrorCode.QUESTION_OPTIONS_INVALID, "判断题必须恰好 2 个选项且 1 个正确");
            }
        }
    }

    private void applyQuestion(Question question, QuestionRequest request) {
        question.setStageId(request.getStageId());
        question.setQuestionType(normalizeType(request.getQuestionType()));
        question.setDifficulty(normalizeDifficulty(request.getDifficulty()));
        question.setDimensionId(request.getDimensionId());
        question.setStem(request.getStem().trim());
        question.setAnalysis(trimToNull(request.getAnalysis()));
        question.setReferenceAnswer(trimToNull(request.getReferenceAnswer()));
        question.setFullScore(request.getFullScore());
        question.setPassRatio(request.getPassRatio());
    }

    private void saveOptions(Long questionId, List<QuestionOptionRequest> options, String type) {
        if (normalizeType(type) == null || "short_answer".equals(normalizeType(type))
                || options == null || options.isEmpty()) {
            return;
        }
        int order = 1;
        for (QuestionOptionRequest request : options) {
            QuestionOption option = new QuestionOption();
            option.setQuestionId(questionId);
            option.setOptionKey(String.valueOf((char) ('A' + order - 1)));
            option.setContent(request.getContent().trim());
            option.setIsCorrect(Boolean.TRUE.equals(request.getIsCorrect()) ? 1 : 0);
            option.setSortOrder(order++);
            questionOptionMapper.insert(option);
        }
    }

    private void saveScoringPoints(Long questionId, List<QuestionScoringPointRequest> points, String type) {
        if (!"short_answer".equals(normalizeType(type)) || points == null || points.isEmpty()) {
            return;
        }
        int order = 1;
        for (QuestionScoringPointRequest request : points) {
            QuestionScoringPoint point = new QuestionScoringPoint();
            point.setQuestionId(questionId);
            point.setContent(request.getContent().trim());
            point.setScore(request.getScore());
            point.setSortOrder(order++);
            questionScoringPointMapper.insert(point);
        }
    }

    private QuestionSummaryVO toSummary(Question question, Map<Long, Stage> stages,
                                        Map<Long, Subject> subjects, Map<Long, AbilityDimension> dimensions) {
        Stage stage = stages.get(question.getStageId());
        Subject subject = stage == null ? null : subjects.get(stage.getSubjectId());
        AbilityDimension dimension = dimensions.get(question.getDimensionId());
        return new QuestionSummaryVO(
                String.valueOf(question.getId()),
                question.getStageId() == null ? null : String.valueOf(question.getStageId()),
                subject == null ? null : String.valueOf(subject.getId()),
                subject == null ? null : subject.getName(),
                stage == null ? null : stage.getName(),
                question.getQuestionType(),
                question.getDifficulty(),
                question.getDimensionId() == null ? null : String.valueOf(question.getDimensionId()),
                dimension == null ? null : dimension.getName(),
                question.getStem(),
                question.getStatus(),
                toInstant(question.getCreatedAt()),
                toInstant(question.getUpdatedAt())
        );
    }

    private QuestionDetailVO toDetail(Question question) {
        Stage stage = stageMapper.selectById(question.getStageId());
        Subject subject = stage == null ? null : subjectMapper.selectById(stage.getSubjectId());
        AbilityDimension dimension = dimensionMapper.selectById(question.getDimensionId());
        List<QuestionOption> optionEntities = questionOptionMapper.selectList(
                new LambdaQueryWrapper<QuestionOption>()
                        .eq(QuestionOption::getQuestionId, question.getId())
                        .orderByAsc(QuestionOption::getSortOrder));
        List<QuestionScoringPoint> pointEntities = questionScoringPointMapper.selectList(
                new LambdaQueryWrapper<QuestionScoringPoint>()
                        .eq(QuestionScoringPoint::getQuestionId, question.getId())
                        .orderByAsc(QuestionScoringPoint::getSortOrder));
        List<QuestionOptionVO> options = optionEntities.stream()
                .map(option -> new QuestionOptionVO(
                        String.valueOf(option.getId()),
                        option.getOptionKey(),
                        option.getContent(),
                        Integer.valueOf(1).equals(option.getIsCorrect()),
                        option.getSortOrder() == null ? 0 : option.getSortOrder()))
                .toList();
        List<QuestionScoringPointVO> points = pointEntities.stream()
                .map(point -> new QuestionScoringPointVO(
                        String.valueOf(point.getId()),
                        point.getContent(),
                        point.getScore(),
                        point.getSortOrder() == null ? 0 : point.getSortOrder()))
                .toList();
        return new QuestionDetailVO(
                String.valueOf(question.getId()),
                question.getStageId() == null ? null : String.valueOf(question.getStageId()),
                subject == null ? null : String.valueOf(subject.getId()),
                subject == null ? null : subject.getName(),
                stage == null ? null : stage.getName(),
                question.getQuestionType(),
                question.getDifficulty(),
                question.getDimensionId() == null ? null : String.valueOf(question.getDimensionId()),
                dimension == null ? null : dimension.getName(),
                question.getStem(),
                question.getAnalysis(),
                question.getReferenceAnswer(),
                question.getFullScore(),
                question.getPassRatio(),
                question.getStatus(),
                options,
                points,
                question.getReviewRemark(),
                question.getCreatedBy() == null ? null : String.valueOf(question.getCreatedBy()),
                question.getReviewedBy() == null ? null : String.valueOf(question.getReviewedBy()),
                toInstant(question.getReviewedAt()),
                toInstant(question.getPublishedAt()),
                toInstant(question.getCreatedAt()),
                toInstant(question.getUpdatedAt())
        );
    }

    private void validateImportFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "请选择要导入的 Excel 文件");
        }
        String name = file.getOriginalFilename() == null ? ""
                : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".xlsx")) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "仅支持 .xlsx 文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BizException(ErrorCode.IMPORT_FILE_INVALID, "文件超过 10MB");
        }
    }

    private Question requireQuestion(Long questionId) {
        Question question = questionMapper.selectById(questionId);
        if (question == null) {
            throw new BizException(ErrorCode.QUESTION_NOT_FOUND);
        }
        return question;
    }

    private Stage requireStage(Long stageId) {
        Stage stage = stageMapper.selectById(stageId);
        if (stage == null) {
            throw new BizException(ErrorCode.STAGE_NOT_FOUND);
        }
        return stage;
    }

    private AbilityDimension requireDimension(Long dimensionId) {
        AbilityDimension dimension = dimensionMapper.selectById(dimensionId);
        if (dimension == null) {
            throw new BizException(ErrorCode.DIMENSION_NOT_FOUND);
        }
        return dimension;
    }

    private static String normalizeType(String value) {
        if (value == null) {
            return null;
        }
        return switch (value.trim()) {
            case "单选", "single_choice" -> "single_choice";
            case "多选", "multiple_choice" -> "multiple_choice";
            case "判断", "true_false" -> "true_false";
            case "简答", "简答题", "short_answer" -> "short_answer";
            default -> null;
        };
    }

    private static String normalizeDifficulty(String value) {
        if (value == null) {
            return null;
        }
        return switch (value.trim()) {
            case "简单", "easy" -> "easy";
            case "中等", "medium" -> "medium";
            case "困难", "hard" -> "hard";
            default -> null;
        };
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

    private record PendingQuestion(Question question,
                                   List<QuestionOptionRequest> options,
                                   List<QuestionScoringPointRequest> scoringPoints) {
    }
}
