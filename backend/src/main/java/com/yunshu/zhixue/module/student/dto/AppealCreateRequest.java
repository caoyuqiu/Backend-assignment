package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AppealCreateRequest {

    @NotNull(message = "简答判分记录不能为空")
    private Long shortAnswerGradingId;

    @NotBlank(message = "请填写申诉理由")
    @Size(max = 2000, message = "申诉理由不能超过 2000 字")
    private String reason;
}
