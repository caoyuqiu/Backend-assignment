package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AbilityDimensionUpdateRequest {

    @NotBlank(message = "请输入维度名称")
    @Size(max = 50, message = "维度名称不能超过 50 字")
    private String name;

    @Size(max = 255, message = "维度描述不能超过 255 字")
    private String description;

    @NotBlank(message = "请选择维度颜色")
    @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "颜色格式应为 #RRGGBB")
    private String color;
}
