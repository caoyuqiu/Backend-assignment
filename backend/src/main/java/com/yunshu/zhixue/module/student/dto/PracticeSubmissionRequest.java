package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/**
 * 交卷请求。answers 必须覆盖票据内全部题目，未作答题目 answer 为 null。
 */
@Data
public class PracticeSubmissionRequest {

    @NotBlank(message = "练习票据不能为空")
    private String practiceTicket;

    @NotBlank(message = "客户端会话键不能为空")
    private String clientSessionKey;

    @Valid
    @NotEmpty(message = "作答列表不能为空")
    private List<Answer> answers;

    private Instant startedAt;

    private Instant completedAt;

    private Integer durationSeconds;

    @Data
    public static class Answer {

        @NotNull(message = "题目不能为空")
        private Long questionId;

        private Integer questionOrder;

        /** 未作答为 null；题型同逐题判分。 */
        private Object answer;

        /** 简答题已判分时必填。 */
        private Long shortAnswerGradingId;

        private Instant answeredAt;
    }
}
