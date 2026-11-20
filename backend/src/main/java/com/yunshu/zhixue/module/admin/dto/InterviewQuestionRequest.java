package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InterviewQuestionRequest {

    @NotNull(message = "请选择所属学科")
    private Long subjectId;

    @NotBlank(message = "请选择难度")
    private String difficulty;

    @NotNull(message = "请选择能力维度")
    private Long dimensionId;

    @NotBlank(message = "请输入题干")
    @Size(max = 5000, message = "题干不能超过 5000 字")
    private String stem;

    @Size(max = 20000, message = "参考要点不能超过 20000 字")
    private String referencePoints;
}
