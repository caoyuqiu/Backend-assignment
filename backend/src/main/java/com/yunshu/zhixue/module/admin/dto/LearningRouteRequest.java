package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LearningRouteRequest {

    /** 仅新建时使用；编辑时不允许变更所属学科。 */
    private Long subjectId;

    @NotBlank(message = "请输入路线名称")
    @Size(max = 100, message = "路线名称最长 100 个字符")
    private String name;

    @NotBlank(message = "请选择难度")
    private String difficulty;

    private String description;
}
