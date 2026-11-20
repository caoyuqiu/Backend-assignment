package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class QuestionScoringPointRequest {

    @NotBlank(message = "采分点内容不能为空")
    private String content;

    @NotNull(message = "请输入采分点分值")
    @DecimalMin(value = "0.01", message = "采分点分值必须大于 0")
    private BigDecimal score;

    private Integer sortOrder;
}
