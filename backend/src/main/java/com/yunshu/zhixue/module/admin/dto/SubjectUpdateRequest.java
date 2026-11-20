package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class SubjectUpdateRequest {

    private String description;

    @Min(value = 1, message = "排序值需大于 0")
    private Integer sortOrder;
}
