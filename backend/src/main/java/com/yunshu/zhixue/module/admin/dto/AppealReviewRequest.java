package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AppealReviewRequest {

    @NotBlank(message = "请选择复核结果")
    private String decision;

    private BigDecimal revisedScore;

    private Boolean revisedIsCorrect;

    @Size(max = 2000, message = "复核意见不能超过 2000 字")
    private String reviewComment;
}
