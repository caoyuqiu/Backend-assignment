package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class InterviewQuestionReviewRequest {

    @NotBlank(message = "请选择审核结果")
    private String decision;

    private String remark;
}
