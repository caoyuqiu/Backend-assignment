package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.Appeal;
import com.yunshu.zhixue.module.admin.entity.ShortAnswerGrading;
import com.yunshu.zhixue.module.admin.mapper.AppealMapper;
import com.yunshu.zhixue.module.admin.mapper.ShortAnswerGradingMapper;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.Question;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import com.yunshu.zhixue.module.student.dto.AppealCreateRequest;
import com.yunshu.zhixue.module.student.vo.AppealDetailVO;
import com.yunshu.zhixue.module.student.vo.AppealEligibilityVO;
import com.yunshu.zhixue.module.student.vo.AppealGradingVO;
import com.yunshu.zhixue.module.student.vo.AppealQuestionVO;
import com.yunshu.zhixue.module.student.vo.AppealVO;
import com.yunshu.zhixue.module.student.vo.PracticeHitPointVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学员端简答申诉（C12）。
 */
@Service
@RequiredArgsConstructor
public class StudentAppealService {

    private static final int APPEAL_WINDOW_DAYS = 7;
    private static final Set<String> STATUSES = Set.of("pending", "approved", "rejected");

    private final AppealMapper appealMapper;
    private final ShortAnswerGradingMapper gradingMapper;
    private final QuestionMapper questionMapper;
    private final AbilityDimensionMapper dimensionMapper;
    private final StudentPracticeService practiceService;
    private final ObjectMapper objectMapper;

    public AppealVO create(Long studentId, AppealCreateRequest request) {
        ShortAnswerGrading grading = gradingMapper.selectById(request.getShortAnswerGradingId());
        if (grading == null || !Objects.equals(grading.getStudentId(), studentId)) {
            throw new BizException(ErrorCode.APPEAL_GRADING_NOT_FOUND);
        }
        if (!"graded".equals(grading.getGradingStatus()) || grading.getGradedAt() == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "当前判分状态不可申诉");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (grading.getGradedAt().plusDays(APPEAL_WINDOW_DAYS).isBefore(now)) {
            throw new BizException(ErrorCode.APPEAL_WINDOW_EXPIRED);
        }
        Long existing = appealMapper.selectCount(new LambdaQueryWrapper<Appeal>()
                .eq(Appeal::getShortAnswerGradingId, grading.getId()));
        if (existing != null && existing > 0) {
            throw new BizException(ErrorCode.APPEAL_ALREADY_EXISTS);
        }
        String reason = request.getReason() == null ? "" : request.getReason().trim();
        if (reason.isEmpty() || reason.length() > 2000) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "申诉理由必须为 1—2000 字");
        }
        Appeal appeal = new Appeal();
        appeal.setStudentId(studentId);
        appeal.setShortAnswerGradingId(grading.getId());
        appeal.setQuestionId(grading.getQuestionId());
        appeal.setReason(reason);
        appeal.setStatus("pending");
        appeal.setOriginalScore(nz(grading.getScore()));
        appeal.setOriginalIsCorrect(Integer.valueOf(1).equals(grading.getIsCorrect()) ? 1 : 0);
        appeal.setCreatedAt(now);
        appeal.setUpdatedAt(now);
        appealMapper.insert(appeal);
        return toVO(appeal, questionMapper.selectById(appeal.getQuestionId()));
    }

    public PageResult<AppealVO> list(Long studentId, String status, long page, long pageSize) {
        LambdaQueryWrapper<Appeal> wrapper = new LambdaQueryWrapper<Appeal>()
                .eq(Appeal::getStudentId, studentId);
        if (status != null && !status.isBlank()) {
            String normalized = status.trim();
            if (!STATUSES.contains(normalized)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "status 不合法");
            }
            wrapper.eq(Appeal::getStatus, normalized);
        }
        wrapper.orderByDesc(Appeal::getCreatedAt);
        Page<Appeal> result = appealMapper.selectPage(
                new Page<>(Math.max(1, page), Math.min(100, Math.max(1, pageSize))), wrapper);
        Set<Long> questionIds = result.getRecords().stream().map(Appeal::getQuestionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Question> questions = questionIds.isEmpty() ? Map.of()
                : questionMapper.selectBatchIds(questionIds).stream()
                        .collect(Collectors.toMap(Question::getId, Function.identity()));
        return PageResult.from(result, appeal -> toVO(appeal, questions.get(appeal.getQuestionId())));
    }

    public AppealDetailVO detail(Long studentId, Long appealId) {
        Appeal appeal = requireAppeal(studentId, appealId);
        ShortAnswerGrading grading = gradingMapper.selectById(appeal.getShortAnswerGradingId());
        Question question = questionMapper.selectById(appeal.getQuestionId());
        AbilityDimension dimension = question == null || question.getDimensionId() == null
                ? null : dimensionMapper.selectById(question.getDimensionId());
        AppealQuestionVO questionVO = question == null ? null : new AppealQuestionVO(
                String.valueOf(question.getId()),
                question.getQuestionType(),
                question.getStem(),
                question.getReferenceAnswer(),
                question.getAnalysis(),
                idString(question.getDimensionId()),
                dimension == null ? null : dimension.getName(),
                question.getFullScore(),
                question.getPassRatio()
        );
        AppealGradingVO gradingVO = grading == null ? null : new AppealGradingVO(
                String.valueOf(grading.getId()),
                grading.getScore(),
                grading.getFullScore(),
                grading.getPassRatio(),
                grading.getIsCorrect() == null ? null : Integer.valueOf(1).equals(grading.getIsCorrect()),
                grading.getGradingStatus(),
                grading.getAiComment(),
                parseHitPoints(grading.getHitPoints()),
                toInstant(grading.getGradedAt())
        );
        return new AppealDetailVO(
                toVO(appeal, question),
                questionVO,
                gradingVO,
                practiceService.answerByGrading(studentId, appeal.getShortAnswerGradingId())
        );
    }

    public AppealEligibilityVO eligibility(Long studentId, Long gradingId) {
        ShortAnswerGrading grading = gradingMapper.selectById(gradingId);
        if (grading == null || !Objects.equals(grading.getStudentId(), studentId)) {
            throw new BizException(ErrorCode.APPEAL_GRADING_NOT_FOUND);
        }
        if (!"graded".equals(grading.getGradingStatus()) || grading.getGradedAt() == null) {
            return new AppealEligibilityVO(false, "NOT_GRADED", null, null);
        }
        Instant eligibleUntil = grading.getGradedAt().plusDays(APPEAL_WINDOW_DAYS)
                .toInstant(ZoneOffset.UTC);
        if (eligibleUntil.isBefore(Instant.now())) {
            return new AppealEligibilityVO(false, "WINDOW_EXPIRED", eligibleUntil, null);
        }
        Appeal existing = appealMapper.selectOne(new LambdaQueryWrapper<Appeal>()
                .eq(Appeal::getShortAnswerGradingId, gradingId)
                .last("LIMIT 1"));
        if (existing != null) {
            return new AppealEligibilityVO(false, "ALREADY_APPEALED", eligibleUntil,
                    String.valueOf(existing.getId()));
        }
        return new AppealEligibilityVO(true, null, eligibleUntil, null);
    }

    private Appeal requireAppeal(Long studentId, Long appealId) {
        Appeal appeal = appealMapper.selectById(appealId);
        if (appeal == null || !Objects.equals(appeal.getStudentId(), studentId)) {
            throw new BizException(ErrorCode.APPEAL_NOT_FOUND);
        }
        return appeal;
    }

    private AppealVO toVO(Appeal appeal, Question question) {
        return new AppealVO(
                String.valueOf(appeal.getId()),
                String.valueOf(appeal.getShortAnswerGradingId()),
                String.valueOf(appeal.getQuestionId()),
                question == null ? null : question.getStem(),
                appeal.getReason(),
                appeal.getStatus(),
                appeal.getOriginalScore(),
                Integer.valueOf(1).equals(appeal.getOriginalIsCorrect()),
                appeal.getRevisedScore(),
                appeal.getRevisedIsCorrect() == null ? null
                        : Integer.valueOf(1).equals(appeal.getRevisedIsCorrect()),
                appeal.getReviewComment(),
                toInstant(appeal.getReviewedAt()),
                toInstant(appeal.getCreatedAt())
        );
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
                            map.get("content") == null ? null : String.valueOf(map.get("content")),
                            decimal(map.get("score")),
                            Boolean.TRUE.equals(map.get("hit"))));
                }
            }
            return result;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static BigDecimal decimal(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String idString(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
