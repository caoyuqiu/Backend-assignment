package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DimensionMappingOrderRequest {

    @NotNull(message = "请输入排序值")
    @Min(value = 0, message = "排序值不能小于 0")
    private Integer sortOrder;
}
