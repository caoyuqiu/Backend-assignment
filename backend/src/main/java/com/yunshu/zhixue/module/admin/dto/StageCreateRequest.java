package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StageCreateRequest {

    @NotBlank(message = "请输入阶段名称")
    @Size(max = 100, message = "阶段名称最长 100 个字符")
    private String name;

    private String description;

    @Min(value = 1, message = "排序值需大于 0")
    private Integer sortOrder;
}
