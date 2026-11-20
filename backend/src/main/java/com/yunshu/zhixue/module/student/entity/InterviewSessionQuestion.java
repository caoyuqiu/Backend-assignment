package com.yunshu.zhixue.module.student.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 面试会话逐题快照、作答与评分（对应 interview_session_questions 表）。
 */
@Data
@TableName("interview_session_questions")
public class InterviewSessionQuestion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long interviewSessionId;
    private Long interviewQuestionId;
    private Long dimensionId;
    private Integer questionOrder;
    private String stemSnapshot;
    private String referencePointsSnapshot;
    private String studentAnswer;
    private String answerSource;
    private BigDecimal score;
    private String aiComment;
    private LocalDateTime answeredAt;
    private LocalDateTime gradedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
