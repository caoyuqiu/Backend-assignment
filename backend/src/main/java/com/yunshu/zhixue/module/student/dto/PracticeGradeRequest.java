package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PracticeGradeRequest {

    @NotBlank(message = "练习票据不能为空")
    private String practiceTicket;

    /** 客户端会话键；缺省时使用票据作为兜底。 */
    private String clientSessionKey;

    @NotNull(message = "题目不能为空")
    private Long questionId;

    private Object answer;
}
