package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.WrongQuestion;
import com.yunshu.zhixue.module.admin.mapper.WrongQuestionMapper;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.Question;
import com.yunshu.zhixue.module.publicapi.entity.Stage;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.StageMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.module.student.dto.WrongQuestionBatchRequest;
import com.yunshu.zhixue.module.student.vo.PracticeAnswerDetailVO;
import com.yunshu.zhixue.module.student.vo.WrongQuestionBatchResultVO;
import com.yunshu.zhixue.module.student.vo.WrongQuestionDetailVO;
import com.yunshu.zhixue.module.student.vo.WrongQuestionStatsVO;
import com.yunshu.zhixue.module.student.vo.WrongQuestionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学员端错题本（C06）：列表、详情、掌握/移除、批量操作与统计。
 */
@Service
@RequiredArgsConstructor
public class WrongQuestionService {

    private static final Set<String> LIST_STATUS = Set.of("pending_review", "mastered");
    private static final Set<String> ERROR_LEVELS = Set.of("light", "medium", "heavy");

    private final WrongQuestionMapper wrongQuestionMapper;
    private final QuestionMapper questionMapper;
    private final StageMapper stageMapper;
    private final SubjectMapper subjectMapper;
    private final AbilityDimensionMapper dimensionMapper;
    private final StudentPracticeService practiceService;

    public PageResult<WrongQuestionVO> list(Long studentId, String status, Long subjectId,
                                            Long dimensionId, String errorLevel,
                                            long page, long pageSize) {
        String normalizedStatus = status == null || status.isBlank()
                ? "pending_review" : status.trim();
        if (!LIST_STATUS.contains(normalizedStatus)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "status 只能为 pending_review 或 mastered");
        }
        String normalizedLevel = errorLevel == null || errorLevel.isBlank()
                ? null : errorLevel.trim();
        if (normalizedLevel != null && !ERROR_LEVELS.contains(normalizedLevel)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "error_level 不合法");
        }
        IPage<WrongQuestion> result = wrongQuestionMapper.selectStudentPage(
                new Page<>(Math.max(1, page), Math.min(100, Math.max(1, pageSize))),
                studentId, normalizedStatus, subjectId, dimensionId, normalizedLevel);
        Map<Long, Question> questions = questions(result.getRecords());
        Meta meta = meta(result.getRecords());
        return PageResult.from(result, wrong -> toVO(wrong, questions.get(wrong.getQuestionId()), meta));
    }

    public WrongQuestionDetailVO detail(Long studentId, Long wrongQuestionId) {
        WrongQuestion wrong = requireWrongQuestion(studentId, wrongQuestionId);
        Question question = questionMapper.selectById(wrong.getQuestionId());
        WrongQuestionVO wrongVO = toVO(wrong, question, meta(List.of(wrong)));
        PracticeAnswerDetailVO latestAnswer = practiceService.latestAnswer(studentId, wrong.getQuestionId());
        return new WrongQuestionDetailVO(wrongVO, latestAnswer);
    }

    public WrongQuestionStatsVO stats(Long studentId) {
        long pending = count(studentId, "pending_review");
        long mastered = count(studentId, "mastered");
        long removed = count(studentId, "removed");
        List<WrongQuestion> pendingQuestions = wrongQuestionMapper.selectList(
                new LambdaQueryWrapper<WrongQuestion>()
                        .eq(WrongQuestion::getStudentId, studentId)
                        .eq(WrongQuestion::getStatus, "pending_review"));
        long light = pendingQuestions.stream().filter(item -> "light".equals(errorLevel(item.getWrongCount()))).count();
        long medium = pendingQuestions.stream().filter(item -> "medium".equals(errorLevel(item.getWrongCount()))).count();
        long heavy = pendingQuestions.stream().filter(item -> "heavy".equals(errorLevel(item.getWrongCount()))).count();
        return new WrongQuestionStatsVO(pending, mastered, removed,
                new WrongQuestionStatsVO.ErrorLevelCounts(light, medium, heavy));
    }

    public WrongQuestionVO updateStatus(Long studentId, Long wrongQuestionId, String targetStatus) {
        if (!"mastered".equals(targetStatus) && !"removed".equals(targetStatus)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "status 只能为 mastered 或 removed");
        }
        WrongQuestion wrong = requireWrongQuestion(studentId, wrongQuestionId);
        if (targetStatus.equals(wrong.getStatus())) {
            return toVO(wrong, questionMapper.selectById(wrong.getQuestionId()), meta(List.of(wrong)));
        }
        if (!"pending_review".equals(wrong.getStatus())) {
            throw new BizException(ErrorCode.WRONG_QUESTION_STATUS_CONFLICT);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        UpdateWrapper<WrongQuestion> update = new UpdateWrapper<WrongQuestion>()
                .eq("id", wrongQuestionId)
                .set("status", targetStatus);
        if ("mastered".equals(targetStatus)) {
            update.set("mastered_at", now);
        } else {
            update.set("removed_at", now);
        }
        wrongQuestionMapper.update(null, update);
        wrong.setStatus(targetStatus);
        if ("mastered".equals(targetStatus)) {
            wrong.setMasteredAt(now);
        } else {
            wrong.setRemovedAt(now);
        }
        return toVO(wrong, questionMapper.selectById(wrong.getQuestionId()), meta(List.of(wrong)));
    }

    public WrongQuestionBatchResultVO batch(Long studentId, WrongQuestionBatchRequest request) {
        String action = request.getAction() == null ? "" : request.getAction().trim();
        String targetStatus;
        if ("mark_mastered".equals(action)) {
            targetStatus = "mastered";
        } else if ("remove".equals(action)) {
            targetStatus = "removed";
        } else {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "action 只能为 mark_mastered 或 remove");
        }
        if (request.getWrongQuestionIds().size() > 100) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "批量操作最多 100 条");
        }
        int success = 0;
        List<WrongQuestionBatchResultVO.FailedItem> failed = new java.util.ArrayList<>();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (Long id : request.getWrongQuestionIds().stream().distinct().toList()) {
            WrongQuestion wrong = wrongQuestionMapper.selectById(id);
            if (wrong == null || !Objects.equals(wrong.getStudentId(), studentId)) {
                failed.add(new WrongQuestionBatchResultVO.FailedItem(
                        String.valueOf(id), ErrorCode.WRONG_QUESTION_NOT_FOUND.getCode(),
                        ErrorCode.WRONG_QUESTION_NOT_FOUND.getDefaultMessage()));
                continue;
            }
            if (targetStatus.equals(wrong.getStatus())) {
                success++;
                continue;
            }
            if (!"pending_review".equals(wrong.getStatus())) {
                failed.add(new WrongQuestionBatchResultVO.FailedItem(
                        String.valueOf(id), ErrorCode.WRONG_QUESTION_STATUS_CONFLICT.getCode(),
                        ErrorCode.WRONG_QUESTION_STATUS_CONFLICT.getDefaultMessage()));
                continue;
            }
            UpdateWrapper<WrongQuestion> update = new UpdateWrapper<WrongQuestion>()
                    .eq("id", id)
                    .set("status", targetStatus);
            if ("mastered".equals(targetStatus)) {
                update.set("mastered_at", now);
            } else {
                update.set("removed_at", now);
            }
            wrongQuestionMapper.update(null, update);
            success++;
        }
        return new WrongQuestionBatchResultVO(success, failed.size(), failed);
    }

    private WrongQuestion requireWrongQuestion(Long studentId, Long id) {
        WrongQuestion wrong = wrongQuestionMapper.selectById(id);
        if (wrong == null || !Objects.equals(wrong.getStudentId(), studentId)) {
            throw new BizException(ErrorCode.WRONG_QUESTION_NOT_FOUND);
        }
        return wrong;
    }

    private long count(Long studentId, String status) {
        Long value = wrongQuestionMapper.selectCount(new LambdaQueryWrapper<WrongQuestion>()
                .eq(WrongQuestion::getStudentId, studentId)
                .eq(WrongQuestion::getStatus, status));
        return value == null ? 0 : value;
    }

    private Map<Long, Question> questions(List<WrongQuestion> wrongs) {
        Set<Long> ids = wrongs.stream().map(WrongQuestion::getQuestionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return questionMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
    }

    private Meta meta(List<WrongQuestion> wrongs) {
        Map<Long, Question> questions = questions(wrongs);
        Set<Long> stageIds = questions.values().stream().map(Question::getStageId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> dimensionIds = questions.values().stream().map(Question::getDimensionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Stage> stages = stageIds.isEmpty() ? Map.of()
                : stageMapper.selectBatchIds(stageIds).stream()
                        .collect(Collectors.toMap(Stage::getId, Function.identity()));
        Set<Long> subjectIds = stages.values().stream().map(Stage::getSubjectId)
                .filter(Objects::nonNull).collect(Collectors.toCollection(HashSet::new));
        Map<Long, Subject> subjects = subjectIds.isEmpty() ? Map.of()
                : subjectMapper.selectBatchIds(subjectIds).stream()
                        .collect(Collectors.toMap(Subject::getId, Function.identity()));
        Map<Long, AbilityDimension> dimensions = dimensionIds.isEmpty() ? Map.of()
                : dimensionMapper.selectBatchIds(dimensionIds).stream()
                        .collect(Collectors.toMap(AbilityDimension::getId, Function.identity()));
        return new Meta(questions, stages, subjects, dimensions);
    }

    private WrongQuestionVO toVO(WrongQuestion wrong, Question question, Meta meta) {
        Stage stage = question == null ? null : meta.stages().get(question.getStageId());
        Subject subject = stage == null ? null : meta.subjects().get(stage.getSubjectId());
        AbilityDimension dimension = question == null ? null
                : meta.dimensions().get(question.getDimensionId());
        return new WrongQuestionVO(
                String.valueOf(wrong.getId()),
                String.valueOf(wrong.getQuestionId()),
                question == null ? null : question.getQuestionType(),
                question == null ? null : question.getStem(),
                stage == null ? null : idString(stage.getSubjectId()),
                subject == null ? null : subject.getName(),
                stage == null ? null : idString(stage.getId()),
                stage == null ? null : stage.getName(),
                question == null ? null : idString(question.getDimensionId()),
                dimension == null ? null : dimension.getName(),
                wrong.getStatus(),
                errorLevel(wrong.getWrongCount()),
                wrong.getWrongCount() == null ? 0 : wrong.getWrongCount(),
                wrong.getConsecutiveCorrectCount() == null ? 0 : wrong.getConsecutiveCorrectCount(),
                toInstant(wrong.getLastWrongAt()),
                toInstant(wrong.getLastCorrectAt()),
                toInstant(wrong.getMasteredAt()),
                toInstant(wrong.getRemovedAt()),
                question != null && "published".equals(question.getStatus())
        );
    }

    private static String errorLevel(Integer wrongCount) {
        int count = wrongCount == null ? 0 : wrongCount;
        if (count >= 3) {
            return "heavy";
        }
        if (count == 2) {
            return "medium";
        }
        return "light";
    }

    private static String idString(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static java.time.Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }

    private record Meta(Map<Long, Question> questions, Map<Long, Stage> stages,
                        Map<Long, Subject> subjects,
                        Map<Long, AbilityDimension> dimensions) {
    }
}
