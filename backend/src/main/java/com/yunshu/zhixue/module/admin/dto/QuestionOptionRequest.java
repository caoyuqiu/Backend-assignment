package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class QuestionOptionRequest {

    private String optionKey;

    @NotBlank(message = "选项内容不能为空")
    private String content;

    @NotNull(message = "请指定选项是否正确")
    private Boolean isCorrect;

    private Integer sortOrder;
}
