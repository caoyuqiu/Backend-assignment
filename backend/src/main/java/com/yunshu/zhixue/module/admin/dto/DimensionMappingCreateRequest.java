package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DimensionMappingCreateRequest {

    @NotNull(message = "请选择能力维度")
    private Long dimensionId;

    @NotBlank(message = "请选择目标类型")
    private String targetType;

    @NotNull(message = "请选择映射目标")
    private Long targetId;

    @Min(value = 0, message = "排序值不能小于 0")
    private Integer sortOrder;
}
