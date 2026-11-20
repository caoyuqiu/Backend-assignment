package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InterviewAnswerRequest {

    @NotNull(message = "题目不能为空")
    private Long interviewQuestionId;

    @NotBlank(message = "请输入回答")
    @Size(max = 5000, message = "回答不能超过 5000 字")
    private String answer;

    private String answerSource;
}
