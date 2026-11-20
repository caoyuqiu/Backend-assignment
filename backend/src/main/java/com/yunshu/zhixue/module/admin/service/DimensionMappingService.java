package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.DimensionMappingCreateRequest;
import com.yunshu.zhixue.module.admin.dto.DimensionMappingOrderRequest;
import com.yunshu.zhixue.module.admin.entity.DimensionMapping;
import com.yunshu.zhixue.module.admin.mapper.DimensionMappingMapper;
import com.yunshu.zhixue.module.admin.vo.DimensionMappingListVO;
import com.yunshu.zhixue.module.admin.vo.DimensionMappingStatusVO;
import com.yunshu.zhixue.module.admin.vo.DimensionMappingVO;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.entity.Course;
import com.yunshu.zhixue.module.publicapi.entity.Stage;
import com.yunshu.zhixue.module.publicapi.entity.Subject;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import com.yunshu.zhixue.module.publicapi.mapper.CourseMapper;
import com.yunshu.zhixue.module.publicapi.mapper.StageMapper;
import com.yunshu.zhixue.module.publicapi.mapper.SubjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 能力维度到推荐课程/阶段的映射（A10）。
 */
@Service
@RequiredArgsConstructor
public class DimensionMappingService {

    private static final String TARGET_STAGE = "stage";
    private static final String TARGET_COURSE = "course";

    private final DimensionMappingMapper mappingMapper;
    private final AbilityDimensionMapper dimensionMapper;
    private final StageMapper stageMapper;
    private final CourseMapper courseMapper;
    private final SubjectMapper subjectMapper;
    private final OperationLogService operationLogService;

    public DimensionMappingListVO list(Long dimensionId, String targetType) {
        List<AbilityDimension> dimensions = dimensionMapper.selectList(
                new LambdaQueryWrapper<AbilityDimension>().orderByAsc(AbilityDimension::getSortOrder));
        Map<Long, AbilityDimension> dimensionMap = dimensions.stream()
                .collect(Collectors.toMap(AbilityDimension::getId, Function.identity()));
        Map<Long, Integer> dimensionOrder = dimensions.stream()
                .collect(Collectors.toMap(AbilityDimension::getId, AbilityDimension::getSortOrder));

        List<DimensionMapping> all = mappingMapper.selectList(null);
        Map<Long, Long> counts = all.stream()
                .collect(Collectors.groupingBy(DimensionMapping::getDimensionId, Collectors.counting()));
        List<DimensionMappingStatusVO> status = dimensions.stream()
                .map(dimension -> new DimensionMappingStatusVO(
                        String.valueOf(dimension.getId()),
                        dimension.getName(),
                        counts.getOrDefault(dimension.getId(), 0L) > 0,
                        counts.getOrDefault(dimension.getId(), 0L)))
                .toList();

        String normalizedType = targetType == null || targetType.isBlank()
                ? null : normalizeTargetType(targetType);
        List<DimensionMapping> filtered = all.stream()
                .filter(mapping -> dimensionId == null || dimensionId.equals(mapping.getDimensionId()))
                .filter(mapping -> normalizedType == null || normalizedType.equals(mapping.getTargetType()))
                .sorted(Comparator
                        .comparingInt((DimensionMapping mapping) ->
                                dimensionOrder.getOrDefault(mapping.getDimensionId(), Integer.MAX_VALUE))
                        .thenComparingInt(mapping ->
                                mapping.getSortOrder() == null ? 0 : mapping.getSortOrder())
                        .thenComparing(DimensionMapping::getId))
                .toList();

        return new DimensionMappingListVO(toVOs(filtered, dimensionMap), status);
    }

    @Transactional
    public DimensionMappingVO create(DimensionMappingCreateRequest request, HttpServletRequest servletRequest) {
        AbilityDimension dimension = requireDimension(request.getDimensionId());
        String targetType = normalizeTargetType(request.getTargetType());
        requireTarget(targetType, request.getTargetId());
        Long duplicate = mappingMapper.selectCount(new LambdaQueryWrapper<DimensionMapping>()
                .eq(DimensionMapping::getDimensionId, request.getDimensionId())
                .eq(DimensionMapping::getTargetType, targetType)
                .eq(DimensionMapping::getTargetId, request.getTargetId()));
        if (duplicate != null && duplicate > 0) {
            throw new BizException(ErrorCode.MAPPING_ALREADY_EXISTS);
        }
        int sortOrder = request.getSortOrder() == null
                ? nextSortOrder(request.getDimensionId(), targetType)
                : request.getSortOrder();

        DimensionMapping mapping = new DimensionMapping();
        mapping.setDimensionId(request.getDimensionId());
        mapping.setTargetType(targetType);
        mapping.setTargetId(request.getTargetId());
        mapping.setSortOrder(sortOrder);
        mappingMapper.insert(mapping);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("mapping_id", String.valueOf(mapping.getId()));
        detail.put("dimension_id", String.valueOf(mapping.getDimensionId()));
        detail.put("target_type", targetType);
        detail.put("target_id", String.valueOf(mapping.getTargetId()));
        detail.put("sort_order", sortOrder);
        operationLogService.record("dimension_mapping.create", "dimension_mapping",
                String.valueOf(mapping.getId()), "success", detail, servletRequest);
        return toVO(mapping, dimension);
    }

    @Transactional
    public DimensionMappingVO updateOrder(Long mappingId, DimensionMappingOrderRequest request,
                                          HttpServletRequest servletRequest) {
        DimensionMapping mapping = requireMapping(mappingId);
        Integer beforeSortOrder = mapping.getSortOrder();
        mappingMapper.update(null, new UpdateWrapper<DimensionMapping>()
                .eq("id", mappingId)
                .set("sort_order", request.getSortOrder()));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("mapping_id", String.valueOf(mappingId));
        detail.put("before_sort_order", beforeSortOrder);
        detail.put("after_sort_order", request.getSortOrder());
        operationLogService.record("dimension_mapping.update", "dimension_mapping",
                String.valueOf(mappingId), "success", detail, servletRequest);
        mapping.setSortOrder(request.getSortOrder());
        return toVO(mapping, requireDimension(mapping.getDimensionId()));
    }

    @Transactional
    public Map<String, Object> delete(Long mappingId, HttpServletRequest servletRequest) {
        DimensionMapping mapping = requireMapping(mappingId);
        mappingMapper.deleteById(mappingId);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("mapping_id", String.valueOf(mappingId));
        detail.put("dimension_id", String.valueOf(mapping.getDimensionId()));
        detail.put("target_type", mapping.getTargetType());
        detail.put("target_id", String.valueOf(mapping.getTargetId()));
        operationLogService.record("dimension_mapping.delete", "dimension_mapping",
                String.valueOf(mappingId), "success", detail, servletRequest);
        return Map.of("deleted", true);
    }

    private List<DimensionMappingVO> toVOs(List<DimensionMapping> mappings,
                                           Map<Long, AbilityDimension> dimensions) {
        Set<Long> stageIds = mappings.stream()
                .filter(mapping -> TARGET_STAGE.equals(mapping.getTargetType()))
                .map(DimensionMapping::getTargetId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> courseIds = mappings.stream()
                .filter(mapping -> TARGET_COURSE.equals(mapping.getTargetType()))
                .map(DimensionMapping::getTargetId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Stage> stages = stageIds.isEmpty() ? Map.of()
                : stageMapper.selectBatchIds(stageIds).stream()
                        .collect(Collectors.toMap(Stage::getId, Function.identity()));
        Map<Long, Course> courses = courseIds.isEmpty() ? Map.of()
                : courseMapper.selectBatchIds(courseIds).stream()
                        .collect(Collectors.toMap(Course::getId, Function.identity()));
        Set<Long> subjectIds = new java.util.HashSet<>();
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

        return mappings.stream().map(mapping -> {
            AbilityDimension dimension = dimensions.get(mapping.getDimensionId());
            String targetName;
            Long subjectId;
            if (TARGET_STAGE.equals(mapping.getTargetType())) {
                Stage stage = stages.get(mapping.getTargetId());
                targetName = stage == null ? null : stage.getName();
                subjectId = stage == null ? null : stage.getSubjectId();
            } else {
                Course course = courses.get(mapping.getTargetId());
                targetName = course == null ? null : course.getTitle();
                subjectId = course == null ? null : course.getSubjectId();
            }
            Subject subject = subjectId == null ? null : subjects.get(subjectId);
            return new DimensionMappingVO(
                    String.valueOf(mapping.getId()),
                    String.valueOf(mapping.getDimensionId()),
                    dimension == null ? null : dimension.getName(),
                    mapping.getTargetType(),
                    String.valueOf(mapping.getTargetId()),
                    targetName,
                    subjectId == null ? null : String.valueOf(subjectId),
                    subject == null ? null : subject.getName(),
                    mapping.getSortOrder()
            );
        }).toList();
    }

    private DimensionMappingVO toVO(DimensionMapping mapping, AbilityDimension dimension) {
        String targetName;
        Long subjectId;
        if (TARGET_STAGE.equals(mapping.getTargetType())) {
            Stage stage = stageMapper.selectById(mapping.getTargetId());
            targetName = stage == null ? null : stage.getName();
            subjectId = stage == null ? null : stage.getSubjectId();
        } else {
            Course course = courseMapper.selectById(mapping.getTargetId());
            targetName = course == null ? null : course.getTitle();
            subjectId = course == null ? null : course.getSubjectId();
        }
        Subject subject = subjectId == null ? null : subjectMapper.selectById(subjectId);
        return new DimensionMappingVO(
                String.valueOf(mapping.getId()),
                String.valueOf(mapping.getDimensionId()),
                dimension == null ? null : dimension.getName(),
                mapping.getTargetType(),
                String.valueOf(mapping.getTargetId()),
                targetName,
                subjectId == null ? null : String.valueOf(subjectId),
                subject == null ? null : subject.getName(),
                mapping.getSortOrder()
        );
    }

    private int nextSortOrder(Long dimensionId, String targetType) {
        List<DimensionMapping> mappings = mappingMapper.selectList(
                new LambdaQueryWrapper<DimensionMapping>()
                        .eq(DimensionMapping::getDimensionId, dimensionId)
                        .eq(DimensionMapping::getTargetType, targetType));
        return mappings.stream()
                .map(DimensionMapping::getSortOrder)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + 1;
    }

    private void requireTarget(String targetType, Long targetId) {
        if (TARGET_STAGE.equals(targetType)) {
            if (stageMapper.selectById(targetId) == null) {
                throw new BizException(ErrorCode.MAPPING_TARGET_NOT_FOUND);
            }
            return;
        }
        Course course = courseMapper.selectById(targetId);
        if (course == null || course.getDeletedAt() != null) {
            throw new BizException(ErrorCode.MAPPING_TARGET_NOT_FOUND);
        }
    }

    private AbilityDimension requireDimension(Long dimensionId) {
        AbilityDimension dimension = dimensionMapper.selectById(dimensionId);
        if (dimension == null) {
            throw new BizException(ErrorCode.DIMENSION_NOT_FOUND);
        }
        return dimension;
    }

    private DimensionMapping requireMapping(Long mappingId) {
        DimensionMapping mapping = mappingMapper.selectById(mappingId);
        if (mapping == null) {
            throw new BizException(ErrorCode.MAPPING_NOT_FOUND);
        }
        return mapping;
    }

    private static String normalizeTargetType(String value) {
        if (value == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "目标类型不能为空");
        }
        String normalized = value.trim().toLowerCase();
        if (!TARGET_STAGE.equals(normalized) && !TARGET_COURSE.equals(normalized)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "目标类型只能为 stage 或 course");
        }
        return normalized;
    }
}
