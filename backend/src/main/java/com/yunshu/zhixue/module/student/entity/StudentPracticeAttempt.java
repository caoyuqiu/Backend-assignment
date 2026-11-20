package com.yunshu.zhixue.module.student.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 刷题逐次作答明细（对应 student_practice_attempts 表）。
 *
 * <p>用于能力中心按全部有效作答统计维度分；只记录 graded 的作答。</p>
 */
@Data
@TableName("student_practice_attempts")
public class StudentPracticeAttempt {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private String clientSessionKey;
    private Long questionId;
    private Long dimensionId;
    private String questionType;
    private Long shortAnswerGradingId;
    private BigDecimal score;
    private BigDecimal fullScore;
    private Integer isCorrect;
    private String gradingStatus;
    private LocalDateTime answeredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
