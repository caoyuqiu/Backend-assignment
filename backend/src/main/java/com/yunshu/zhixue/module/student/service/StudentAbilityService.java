package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.DimensionMapping;
import com.yunshu.zhixue.module.admin.mapper.DimensionMappingMapper;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.Course;
import com.yunshu.zhixue.module.publicapi.entity.Stage;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.CourseMapper;
import com.yunshu.zhixue.module.publicapi.mapper.QuestionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.StageMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import com.yunshu.zhixue.module.student.entity.InterviewReport;
import com.yunshu.zhixue.module.student.entity.InterviewReportDimension;
import com.yunshu.zhixue.module.student.mapper.InterviewReportDimensionMapper;
import com.yunshu.zhixue.module.student.mapper.InterviewReportMapper;
import com.yunshu.zhixue.module.student.mapper.StudentPracticeAttemptMapper;
import com.yunshu.zhixue.module.student.vo.AbilityCompositeDimensionVO;
import com.yunshu.zhixue.module.student.vo.AbilityInterviewDimensionVO;
import com.yunshu.zhixue.module.student.vo.AbilityOverviewVO;
import com.yunshu.zhixue.module.student.vo.AbilityPracticeDimensionVO;
import com.yunshu.zhixue.module.student.vo.AbilityPracticeScoreRow;
import com.yunshu.zhixue.module.student.vo.AbilityRecommendationDimensionVO;
import com.yunshu.zhixue.module.student.vo.AbilityRecommendationItemVO;
import com.yunshu.zhixue.module.student.vo.AbilityRecommendationVO;
import com.yunshu.zhixue.module.student.vo.AbilityWeakestDimensionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学员端能力中心（C09）：刷题/面试/综合六维聚合与薄弱维度推荐。
 */
@Service
@RequiredArgsConstructor
public class StudentAbilityService {

    private static final String TARGET_STAGE = "stage";
    private static final String TARGET_COURSE = "course";

    private final AbilityDimensionMapper dimensionMapper;
    private final StudentPracticeAttemptMapper practiceAttemptMapper;
    private final InterviewReportMapper reportMapper;
    private final InterviewReportDimensionMapper reportDimensionMapper;
    private final DimensionMappingMapper mappingMapper;
    private final StageMapper stageMapper;
    private final CourseMapper courseMapper;
    private final SubjectMapper subjectMapper;
    private final QuestionMapper questionMapper;

    public AbilityOverviewVO overview(Long studentId, Long subjectId) {
        List<AbilityDimension> dimensions = dimensions();
        Map<Long, AbilityPracticeScoreRow> practiceScores = practiceAttemptMapper
                .selectDimensionScores(studentId).stream()
                .collect(Collectors.toMap(AbilityPracticeScoreRow::getDimensionId, Function.identity(),
                        (a, b) -> a));
        Map<Long, InterviewReportDimension> interviewScores = latestInterviewScores(studentId, subjectId);

        List<AbilityPracticeDimensionVO> practice = dimensions.stream()
                .map(dimension -> {
                    AbilityPracticeScoreRow row = practiceScores.get(dimension.getId());
                    return new AbilityPracticeDimensionVO(
                            String.valueOf(dimension.getId()),
                            dimension.getCode(),
                            dimension.getName(),
                            dimension.getColor(),
                            row == null ? null : normalizeScore(row.getScore()),
                            row == null || row.getAnsweredCount() == null ? 0 : row.getAnsweredCount()
                    );
                })
                .toList();
        List<AbilityInterviewDimensionVO> interview = dimensions.stream()
                .map(dimension -> {
                    InterviewReportDimension row = interviewScores.get(dimension.getId());
                    return new AbilityInterviewDimensionVO(
                            String.valueOf(dimension.getId()),
                            dimension.getCode(),
                            dimension.getName(),
                            dimension.getColor(),
                            row == null ? null : normalizeScore(row.getScore()),
                            row == null || row.getQuestionCount() == null ? 0 : row.getQuestionCount()
                    );
                })
                .toList();

        Map<Long, BigDecimal> practiceMap = practice.stream()
                .filter(item -> item.score() != null)
                .collect(Collectors.toMap(item -> Long.valueOf(item.dimensionId()), AbilityPracticeDimensionVO::score));
        Map<Long, BigDecimal> interviewMap = interview.stream()
                .filter(item -> item.score() != null)
                .collect(Collectors.toMap(item -> Long.valueOf(item.dimensionId()), AbilityInterviewDimensionVO::score));
        Map<Long, BigDecimal> compositeMap = new HashMap<>();
        for (AbilityDimension dimension : dimensions) {
            List<BigDecimal> available = new ArrayList<>();
            if (practiceMap.containsKey(dimension.getId())) {
                available.add(practiceMap.get(dimension.getId()));
            }
            if (interviewMap.containsKey(dimension.getId())) {
                available.add(interviewMap.get(dimension.getId()));
            }
            if (!available.isEmpty()) {
                BigDecimal sum = available.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
                compositeMap.put(dimension.getId(),
                        sum.divide(BigDecimal.valueOf(available.size()), 2, RoundingMode.HALF_UP));
            }
        }

        List<AbilityCompositeDimensionVO> composite = dimensions.stream()
                .map(dimension -> new AbilityCompositeDimensionVO(
                        String.valueOf(dimension.getId()),
                        dimension.getCode(),
                        dimension.getName(),
                        dimension.getColor(),
                        compositeMap.get(dimension.getId())
                ))
                .toList();
        List<AbilityWeakestDimensionVO> weakest = dimensions.stream()
                .filter(dimension -> compositeMap.containsKey(dimension.getId()))
                .sorted(Comparator.comparing((AbilityDimension dimension) -> compositeMap.get(dimension.getId()))
                        .thenComparing(AbilityDimension::getSortOrder, Comparator.nullsLast(Integer::compareTo)))
                .map(dimension -> new AbilityWeakestDimensionVO(
                        String.valueOf(dimension.getId()),
                        dimension.getCode(),
                        dimension.getName(),
                        dimension.getColor(),
                        compositeMap.get(dimension.getId()),
                        practiceMap.containsKey(dimension.getId()),
                        interviewMap.containsKey(dimension.getId())
                ))
                .toList();
        return new AbilityOverviewVO(practice, interview, composite, weakest, !weakest.isEmpty());
    }

    public AbilityRecommendationVO recommendations(Long dimensionId, Long subjectId) {
        AbilityDimension dimension = dimensionMapper.selectById(dimensionId);
        if (dimension == null) {
            throw new BizException(ErrorCode.DIMENSION_NOT_FOUND);
        }
        List<DimensionMapping> mappings = mappingMapper.selectList(
                new LambdaQueryWrapper<DimensionMapping>()
                        .eq(DimensionMapping::getDimensionId, dimensionId)
                        .orderByAsc(DimensionMapping::getSortOrder)
                        .orderByAsc(DimensionMapping::getId));
        Set<Long> stageIds = mappings.stream()
                .filter(mapping -> TARGET_STAGE.equals(mapping.getTargetType()))
                .map(DimensionMapping::getTargetId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        Set<Long> courseIds = mappings.stream()
                .filter(mapping -> TARGET_COURSE.equals(mapping.getTargetType()))
                .map(DimensionMapping::getTargetId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        Map<Long, Stage> stages = stageIds.isEmpty() ? Map.of()
                : stageMapper.selectBatchIds(stageIds).stream()
                        .collect(Collectors.toMap(Stage::getId, Function.identity()));
        Map<Long, Course> courses = courseIds.isEmpty() ? Map.of()
                : courseMapper.selectBatchIds(courseIds).stream()
                        .filter(course -> course.getDeletedAt() == null)
                        .collect(Collectors.toMap(Course::getId, Function.identity()));
        Set<Long> subjectIds = new HashSet<>();
        stages.values().forEach(stage -> {
            if (stage.getSubjectId() != null) {
                subjectIds.add(stage.getSubjectId());
            }
        });
        courses.values().forEach(course -> {
            if (course.getSubjectId() != null) {
                subjectIds.add(course.getSubjectId());
            }
        });
        Map<Long, Subject> subjects = subjectIds.isEmpty() ? Map.of()
                : subjectMapper.selectBatchIds(subjectIds).stream()
                        .collect(Collectors.toMap(Subject::getId, Function.identity()));

        List<AbilityRecommendationItemVO> items = new ArrayList<>();
        for (DimensionMapping mapping : mappings) {
            if (TARGET_STAGE.equals(mapping.getTargetType())) {
                Stage stage = stages.get(mapping.getTargetId());
                if (stage == null) {
                    continue;
                }
                long publishedCount = value(questionMapper.countPublishedByStage(stage.getId()));
                if (publishedCount <= 0) {
                    continue;
                }
                Subject subject = subjects.get(stage.getSubjectId());
                items.add(new AbilityRecommendationItemVO(
                        TARGET_STAGE,
                        String.valueOf(stage.getId()),
                        stage.getName(),
                        idString(stage.getSubjectId()),
                        subject == null ? null : subject.getName(),
                        Objects.equals(subjectId, stage.getSubjectId()),
                        stage.getDescription(),
                        null,
                        publishedCount
                ));
            } else if (TARGET_COURSE.equals(mapping.getTargetType())) {
                Course course = courses.get(mapping.getTargetId());
                if (course == null) {
                    continue;
                }
                Subject subject = subjects.get(course.getSubjectId());
                items.add(new AbilityRecommendationItemVO(
                        TARGET_COURSE,
                        String.valueOf(course.getId()),
                        course.getTitle(),
                        idString(course.getSubjectId()),
                        subject == null ? null : subject.getName(),
                        Objects.equals(subjectId, course.getSubjectId()),
                        course.getDescription(),
                        course.getCoverUrl(),
                        null
                ));
            }
        }
        // 稳定排序：同学科优先，组内保持 A10 配置的 sort_order。
        items.sort(Comparator.comparing(AbilityRecommendationItemVO::sameSubject).reversed());

        String description = hasText(dimension.getDescription()) ? dimension.getDescription().trim() : null;
        String generalAdvice = items.isEmpty()
                ? (description == null ? "" : description + " ")
                        + "当前暂无已配置的推荐内容，可先在题库中选择该维度题目进行练习，积累更多能力数据。"
                : (description == null ? "" : description + " ")
                        + "建议优先完成同学科的推荐内容，并结合刷题与 AI 面试持续复盘。";
        AbilityRecommendationDimensionVO dimensionVO = new AbilityRecommendationDimensionVO(
                String.valueOf(dimension.getId()),
                dimension.getCode(),
                dimension.getName(),
                dimension.getDescription(),
                dimension.getColor()
        );
        return new AbilityRecommendationVO(dimensionVO, items, generalAdvice);
    }

    private Map<Long, InterviewReportDimension> latestInterviewScores(Long studentId, Long subjectId) {
        LambdaQueryWrapper<InterviewReport> wrapper = new LambdaQueryWrapper<InterviewReport>()
                .eq(InterviewReport::getStudentId, studentId)
                .orderByDesc(InterviewReport::getGeneratedAt)
                .last("LIMIT 1");
        if (subjectId != null) {
            wrapper.eq(InterviewReport::getSubjectId, subjectId);
        }
        InterviewReport report = reportMapper.selectOne(wrapper);
        if (report == null) {
            return Map.of();
        }
        return reportDimensionMapper.selectList(new LambdaQueryWrapper<InterviewReportDimension>()
                        .eq(InterviewReportDimension::getReportId, report.getId()))
                .stream()
                .collect(Collectors.toMap(InterviewReportDimension::getDimensionId, Function.identity(),
                        (a, b) -> a));
    }

    private List<AbilityDimension> dimensions() {
        return dimensionMapper.selectList(new LambdaQueryWrapper<AbilityDimension>()
                .orderByAsc(AbilityDimension::getSortOrder));
    }

    private static BigDecimal normalizeScore(BigDecimal score) {
        if (score == null) {
            return null;
        }
        BigDecimal bounded = score.max(BigDecimal.ZERO).min(BigDecimal.valueOf(100));
        return bounded.setScale(2, RoundingMode.HALF_UP);
    }

    private static long value(Long value) {
        return value == null ? 0L : value;
    }

    private static String idString(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
