package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class QuestionRequest {

    @NotNull(message = "请选择阶段")
    private Long stageId;

    @NotBlank(message = "请选择题型")
    private String questionType;

    @NotBlank(message = "请选择难度")
    private String difficulty;

    @NotNull(message = "请选择能力维度")
    private Long dimensionId;

    @NotBlank(message = "请输入题干")
    private String stem;

    private String analysis;

    private String referenceAnswer;

    @NotNull(message = "请输入满分")
    @DecimalMin(value = "0.01", message = "满分必须大于 0")
    private BigDecimal fullScore;

    @NotNull(message = "请输入及格线")
    @DecimalMin(value = "0", message = "及格线不能小于 0")
    @DecimalMax(value = "100", message = "及格线不能大于 100")
    private BigDecimal passRatio;

    private List<QuestionOptionRequest> options;

    private List<QuestionScoringPointRequest> scoringPoints;
}
