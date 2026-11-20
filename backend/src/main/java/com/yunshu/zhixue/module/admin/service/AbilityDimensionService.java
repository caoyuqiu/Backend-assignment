package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.AbilityDimensionUpdateRequest;
import com.yunshu.zhixue.module.admin.mapper.DimensionStatsMapper;
import com.yunshu.zhixue.module.admin.vo.AbilityDimensionAdminVO;
import com.yunshu.zhixue.module.admin.vo.DimensionStatsRow;
import com.yunshu.zhixue.module.publicapi.entity.AbilityDimension;
import com.yunshu.zhixue.module.publicapi.mapper.AbilityDimensionMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 能力维度管理（A09）：固定 6 个维度，仅允许编辑名称、描述和颜色。
 */
@Service
@RequiredArgsConstructor
public class AbilityDimensionService {

    private final AbilityDimensionMapper dimensionMapper;
    private final DimensionStatsMapper dimensionStatsMapper;
    private final OperationLogService operationLogService;

    public List<AbilityDimensionAdminVO> list() {
        Map<Long, Long> questionCounts = counts(dimensionStatsMapper.countQuestionsByDimension());
        Map<Long, Long> interviewCounts = counts(dimensionStatsMapper.countInterviewQuestionsByDimension());
        return dimensionMapper.selectList(new LambdaQueryWrapper<AbilityDimension>()
                        .orderByAsc(AbilityDimension::getSortOrder))
                .stream()
                .map(dimension -> toVO(dimension, questionCounts, interviewCounts))
                .toList();
    }

    @Transactional
    public AbilityDimensionAdminVO update(Long dimensionId, AbilityDimensionUpdateRequest request,
                                          HttpServletRequest servletRequest) {
        AbilityDimension dimension = dimensionMapper.selectById(dimensionId);
        if (dimension == null) {
            throw new BizException(ErrorCode.DIMENSION_NOT_FOUND);
        }
        String name = request.getName().trim();
        Long conflict = dimensionMapper.selectCount(new LambdaQueryWrapper<AbilityDimension>()
                .eq(AbilityDimension::getName, name)
                .ne(AbilityDimension::getId, dimensionId));
        if (conflict != null && conflict > 0) {
            throw new BizException(ErrorCode.DIMENSION_NAME_EXISTS);
        }
        String color = request.getColor().trim();
        if (!color.matches("^#[0-9a-fA-F]{6}$")) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "颜色格式应为 #RRGGBB");
        }
        String description = trimToNull(request.getDescription());
        String beforeName = dimension.getName();
        String beforeDescription = dimension.getDescription();
        String beforeColor = dimension.getColor();

        dimensionMapper.update(null, new UpdateWrapper<AbilityDimension>()
                .eq("id", dimensionId)
                .set("name", name)
                .set("description", description)
                .set("color", color));

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("dimension_id", String.valueOf(dimensionId));
        detail.put("before_name", beforeName);
        detail.put("after_name", name);
        detail.put("before_description", beforeDescription);
        detail.put("after_description", description);
        detail.put("before_color", beforeColor);
        detail.put("after_color", color);
        operationLogService.record("ability_dimension.update", "ability_dimension",
                String.valueOf(dimensionId), "success", detail, servletRequest);

        AbilityDimension updated = dimensionMapper.selectById(dimensionId);
        Map<Long, Long> questionCounts = counts(dimensionStatsMapper.countQuestionsByDimension());
        Map<Long, Long> interviewCounts = counts(dimensionStatsMapper.countInterviewQuestionsByDimension());
        return toVO(updated, questionCounts, interviewCounts);
    }

    private AbilityDimensionAdminVO toVO(AbilityDimension dimension, Map<Long, Long> questionCounts,
                                         Map<Long, Long> interviewCounts) {
        return new AbilityDimensionAdminVO(
                String.valueOf(dimension.getId()),
                dimension.getCode(),
                dimension.getName(),
                dimension.getDescription(),
                dimension.getColor(),
                dimension.getSortOrder(),
                questionCounts.getOrDefault(dimension.getId(), 0L),
                interviewCounts.getOrDefault(dimension.getId(), 0L)
        );
    }

    private static Map<Long, Long> counts(List<DimensionStatsRow> rows) {
        return rows.stream().collect(Collectors.toMap(
                DimensionStatsRow::getDimensionId,
                row -> row.getTotal() == null ? 0L : row.getTotal(),
                (a, b) -> a));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
