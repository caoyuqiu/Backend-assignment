package com.yunshu.zhixue.module.admin.service;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.InterviewQuestionImportRow;
import com.yunshu.zhixue.module.admin.dto.InterviewQuestionOfflineRequest;
import com.yunshu.zhixue.module.admin.dto.InterviewQuestionRequest;
import com.yunshu.zhixue.module.admin.dto.InterviewQuestionReviewRequest;
import com.yunshu.zhixue.module.admin.vo.ImportRowError;
import com.yunshu.zhixue.module.admin.vo.InterviewQuestionImportResult;
import com.yunshu.zhixue.module.admin.vo.InterviewQuestionVO;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.InterviewQuestion;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.security.AuthContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 面试题库管理（A06）：面试题 CRUD、审核状态机与 Excel 导入。
 */
@Service
@RequiredArgsConstructor
public class InterviewQuestionService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final int MAX_IMPORT_ROWS = 500;

    private final InterviewQuestionMapper interviewQuestionMapper;
    private final SubjectMapper subjectMapper;
    private final AbilityDimensionMapper dimensionMapper;
    private final OperationLogService operationLogService;

    public PageResult<InterviewQuestionVO> list(String status, Long subjectId, String difficulty,
                                                Long dimensionId, String keyword,
                                                long page, long pageSize) {
        LambdaQueryWrapper<InterviewQuestion> wrapper = new LambdaQueryWrapper<>();
        if (hasText(status)) {
            wrapper.eq(InterviewQuestion::getStatus, status.trim());
        }
        if (subjectId != null) {
            wrapper.eq(InterviewQuestion::getSubjectId, subjectId);
        }
        if (hasText(difficulty)) {
            wrapper.eq(InterviewQuestion::getDifficulty, difficulty.trim());
        }
        if (dimensionId != null) {
            wrapper.eq(InterviewQuestion::getDimensionId, dimensionId);
        }
        if (hasText(keyword)) {
            wrapper.like(InterviewQuestion::getStem, keyword.trim());
        }
        wrapper.orderByDesc(InterviewQuestion::getCreatedAt);
        Page<InterviewQuestion> result = interviewQuestionMapper.selectPage(new Page<>(page, pageSize), wrapper);

        Set<Long> subjectIds = result.getRecords().stream()
                .map(InterviewQuestion::getSubjectId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Subject> subjects = subjectIds.isEmpty() ? Map.of()
                : subjectMapper.selectBatchIds(subjectIds).stream()
                        .collect(Collectors.toMap(Subject::getId, Function.identity()));
        Set<Long> dimensionIds = result.getRecords().stream()
                .map(InterviewQuestion::getDimensionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, AbilityDimension> dimensions = dimensionIds.isEmpty() ? Map.of()
                : dimensionMapper.selectBatchIds(dimensionIds).stream()
                        .collect(Collectors.toMap(AbilityDimension::getId, Function.identity()));
        return PageResult.from(result,
                question -> toVO(question, subjects.get(question.getSubjectId()),
                        dimensions.get(question.getDimensionId())));
    }

    public InterviewQuestionVO detail(Long interviewQuestionId) {
        InterviewQuestion question = requireQuestion(interviewQuestionId);
        return toVO(question, subjectMapper.selectById(question.getSubjectId()),
                dimensionMapper.selectById(question.getDimensionId()));
    }

    @Transactional
    public InterviewQuestionVO create(InterviewQuestionRequest request, HttpServletRequest servletRequest) {
        Subject subject = requireSubject(request.getSubjectId());
        AbilityDimension dimension = requireDimension(request.getDimensionId());
        String difficulty = requireDifficulty(request.getDifficulty());
        String stem = trimToNull(request.getStem());
        if (stem == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "题干不能为空");
        }

        InterviewQuestion question = new InterviewQuestion();
        question.setSubjectId(subject.getId());
        question.setDifficulty(difficulty);
        question.setDimensionId(dimension.getId());
        question.setStem(stem);
        question.setReferencePoints(trimToNull(request.getReferencePoints()));
        question.setStatus("pending_review");
        question.setSourceType("manual");
        question.setCreatedBy(AuthContext.currentId());
        interviewQuestionMapper.insert(question);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("interview_question_id", String.valueOf(question.getId()));
        detail.put("subject_id", String.valueOf(subject.getId()));
        detail.put("difficulty", difficulty);
        detail.put("status", "pending_review");
        operationLogService.record("interview_question.create", "interview_question",
                String.valueOf(question.getId()), "success", detail, servletRequest);
        return toVO(requireQuestion(question.getId()), subject, dimension);
    }

    @Transactional
    public InterviewQuestionVO update(Long interviewQuestionId, InterviewQuestionRequest request,
                                      HttpServletRequest servletRequest) {
        InterviewQuestion question = requireQuestion(interviewQuestionId);
        if ("published".equals(question.getStatus())) {
            throw new BizException(ErrorCode.INTERVIEW_QUESTION_PUBLISHED_EDIT_CONFLICT);
        }
        Subject subject = requireSubject(request.getSubjectId());
        AbilityDimension dimension = requireDimension(request.getDimensionId());
        String difficulty = requireDifficulty(request.getDifficulty());
        String stem = trimToNull(request.getStem());
        if (stem == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "题干不能为空");
        }
        String beforeStatus = question.getStatus();

        interviewQuestionMapper.update(null, new UpdateWrapper<InterviewQuestion>()
                .eq("id", interviewQuestionId)
                .set("subject_id", subject.getId())
                .set("difficulty", difficulty)
                .set("dimension_id", dimension.getId())
                .set("stem", stem)
                .set("reference_points", trimToNull(request.getReferencePoints()))
                .set("status", "pending_review")
                .set("review_remark", null)
                .set("reviewed_by", null)
                .set("reviewed_at", null)
                .set("published_at", null));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("interview_question_id", String.valueOf(interviewQuestionId));
        detail.put("before_status", beforeStatus);
        detail.put("after_status", "pending_review");
        operationLogService.record("interview_question.update", "interview_question",
                String.valueOf(interviewQuestionId), "success", detail, servletRequest);
        return toVO(requireQuestion(interviewQuestionId), subject, dimension);
    }

    @Transactional
    public InterviewQuestionVO review(Long interviewQuestionId, InterviewQuestionReviewRequest request,
                                      HttpServletRequest servletRequest) {
        InterviewQuestion question = requireQuestion(interviewQuestionId);
        if (!"pending_review".equals(question.getStatus())) {
            throw new BizException(ErrorCode.INTERVIEW_QUESTION_STATUS_CONFLICT);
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
        interviewQuestionMapper.update(null, new UpdateWrapper<InterviewQuestion>()
                .eq("id", interviewQuestionId)
                .set("status", approved ? "published" : "rejected")
                .set("review_remark", trimToNull(request.getRemark()))
                .set("reviewed_by", AuthContext.currentId())
                .set("reviewed_at", now)
                .set("published_at", approved ? now : null));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("interview_question_id", String.valueOf(interviewQuestionId));
        detail.put("decision", decision);
        detail.put("remark", trimToNull(request.getRemark()));
        operationLogService.record("interview_question.review", "interview_question",
                String.valueOf(interviewQuestionId), "success", detail, servletRequest);
        return toVO(requireQuestion(interviewQuestionId));
    }

    @Transactional
    public InterviewQuestionVO offline(Long interviewQuestionId, InterviewQuestionOfflineRequest request,
                                       HttpServletRequest servletRequest) {
        InterviewQuestion question = requireQuestion(interviewQuestionId);
        if (!"published".equals(question.getStatus())) {
            throw new BizException(ErrorCode.INTERVIEW_QUESTION_STATUS_CONFLICT);
        }
        interviewQuestionMapper.update(null, new UpdateWrapper<InterviewQuestion>()
                .eq("id", interviewQuestionId)
                .set("status", "offline")
                .set("review_remark", trimToNull(request == null ? null : request.getRemark())));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("interview_question_id", String.valueOf(interviewQuestionId));
        detail.put("remark", trimToNull(request == null ? null : request.getRemark()));
        operationLogService.record("interview_question.offline", "interview_question",
                String.valueOf(interviewQuestionId), "success", detail, servletRequest);
        return toVO(requireQuestion(interviewQuestionId));
    }

    @Transactional
    public InterviewQuestionVO resubmit(Long interviewQuestionId, HttpServletRequest servletRequest) {
        InterviewQuestion question = requireQuestion(interviewQuestionId);
        if (!"rejected".equals(question.getStatus()) && !"offline".equals(question.getStatus())) {
            throw new BizException(ErrorCode.INTERVIEW_QUESTION_STATUS_CONFLICT);
        }
        interviewQuestionMapper.update(null, new UpdateWrapper<InterviewQuestion>()
                .eq("id", interviewQuestionId)
                .set("status", "pending_review")
                .set("review_remark", null)
                .set("reviewed_by", null)
                .set("reviewed_at", null)
                .set("published_at", null));
        operationLogService.record("interview_question.resubmit", "interview_question",
                String.valueOf(interviewQuestionId), "success",
                Map.of("interview_question_id", String.valueOf(interviewQuestionId)), servletRequest);
        return toVO(requireQuestion(interviewQuestionId));
    }

    @Transactional
    public InterviewQuestionImportResult importQuestions(MultipartFile file, HttpServletRequest servletRequest) {
        validateImportFile(file);
        List<InterviewQuestionImportRow> rows;
        try (InputStream inputStream = file.getInputStream()) {
            rows = EasyExcel.read(inputStream).head(InterviewQuestionImportRow.class).sheet().doReadSync();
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

        List<ImportRowError> errors = new ArrayList<>();
        List<InterviewQuestion> pendingQuestions = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            int rowNum = i + 2;
            try {
                pendingQuestions.add(parseImportRow(rows.get(i), subjectsByName, dimensionsByName));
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
        Long createdBy = AuthContext.currentId();
        for (InterviewQuestion question : pendingQuestions) {
            question.setCreatedBy(createdBy);
            interviewQuestionMapper.insert(question);
            createdIds.add(String.valueOf(question.getId()));
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("total_rows", rows.size());
        detail.put("success_count", pendingQuestions.size());
        operationLogService.record("interview_question.import", "interview_question", null,
                "success", detail, servletRequest);
        return new InterviewQuestionImportResult(rows.size(), pendingQuestions.size(), 0, List.of(), createdIds);
    }

    public void writeTemplate(HttpServletResponse response) {
        List<List<String>> head = List.of(
                List.of("所属学科"), List.of("难度"), List.of("能力维度"),
                List.of("题干"), List.of("参考要点"));
        List<List<String>> rows = List.of(
                List.of("AI 应用与智能体开发", "中等", "技术深度",
                        "示例面试题题干", "参考要点一；参考要点二"));
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment;filename=interview_question_import_template.xlsx");
        try {
            EasyExcel.write(response.getOutputStream()).head(head).sheet("面试题导入").doWrite(rows);
        } catch (Exception e) {
            throw new BizException(ErrorCode.EXPORT_FILE_GENERATION_FAILED, "模板生成失败");
        }
    }

    private InterviewQuestion parseImportRow(InterviewQuestionImportRow row,
                                             Map<String, Subject> subjectsByName,
                                             Map<String, AbilityDimension> dimensionsByName) {
        String subjectName = trimToNull(row.getSubjectName());
        Subject subject = subjectName == null ? null : subjectsByName.get(subjectName);
        if (subject == null) {
            throw new BizException(ErrorCode.SUBJECT_NOT_FOUND,
                    "所属学科不存在：" + (subjectName == null ? "（空）" : subjectName));
        }
        String difficulty = normalizeDifficulty(row.getDifficulty());
        if (difficulty == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "难度不合法");
        }
        String dimensionName = trimToNull(row.getDimensionName());
        AbilityDimension dimension = dimensionName == null ? null : dimensionsByName.get(dimensionName);
        if (dimension == null) {
            throw new BizException(ErrorCode.DIMENSION_NOT_FOUND,
                    "能力维度不存在：" + (dimensionName == null ? "（空）" : dimensionName));
        }
        String stem = trimToNull(row.getStem());
        if (stem == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "题干不能为空");
        }
        InterviewQuestion question = new InterviewQuestion();
        question.setSubjectId(subject.getId());
        question.setDifficulty(difficulty);
        question.setDimensionId(dimension.getId());
        question.setStem(stem);
        question.setReferencePoints(trimToNull(row.getReferencePoints()));
        question.setStatus("pending_review");
        question.setSourceType("manual");
        return question;
    }

    private InterviewQuestionVO toVO(InterviewQuestion question) {
        return toVO(question, subjectMapper.selectById(question.getSubjectId()),
                dimensionMapper.selectById(question.getDimensionId()));
    }

    private InterviewQuestionVO toVO(InterviewQuestion question, Subject subject,
                                     AbilityDimension dimension) {
        return new InterviewQuestionVO(
                String.valueOf(question.getId()),
                question.getSubjectId() == null ? null : String.valueOf(question.getSubjectId()),
                subject == null ? null : subject.getName(),
                question.getDifficulty(),
                question.getDimensionId() == null ? null : String.valueOf(question.getDimensionId()),
                dimension == null ? null : dimension.getName(),
                question.getStem(),
                question.getReferencePoints(),
                question.getStatus(),
                question.getSourceType(),
                question.getSourceDraftId() == null ? null : String.valueOf(question.getSourceDraftId()),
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

    private InterviewQuestion requireQuestion(Long interviewQuestionId) {
        InterviewQuestion question = interviewQuestionMapper.selectById(interviewQuestionId);
        if (question == null) {
            throw new BizException(ErrorCode.INTERVIEW_QUESTION_NOT_FOUND);
        }
        return question;
    }

    private Subject requireSubject(Long subjectId) {
        Subject subject = subjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new BizException(ErrorCode.SUBJECT_NOT_FOUND);
        }
        return subject;
    }

    private AbilityDimension requireDimension(Long dimensionId) {
        AbilityDimension dimension = dimensionMapper.selectById(dimensionId);
        if (dimension == null) {
            throw new BizException(ErrorCode.DIMENSION_NOT_FOUND);
        }
        return dimension;
    }

    private static String requireDifficulty(String value) {
        String difficulty = normalizeDifficulty(value);
        if (difficulty == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "难度不合法");
        }
        return difficulty;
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
}
