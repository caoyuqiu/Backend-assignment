package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class InterviewStartRequest {

    @NotBlank(message = "client_session_key 不能为空")
    private String clientSessionKey;

    @NotNull(message = "请选择面试方向")
    private Long subjectId;

    @NotBlank(message = "请选择难度")
    private String difficulty;

    @NotNull(message = "请选择题量")
    private Integer questionCount;

    private Boolean recordingConsent;
}
