package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 已完成的练习会话。
 */
@Data
@TableName("practice_sessions")
public class PracticeSession {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private String clientSessionKey;
    private String mode;
    private Long subjectId;
    private Long stageId;
    private Integer totalQuestions;
    private Integer answeredCount;
    private Integer correctCount;
    private Integer wrongCount;
    private Integer ungradedCount;
    private Integer unansweredCount;
    private BigDecimal score;
    private BigDecimal maxScore;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private Integer durationSeconds;
}
