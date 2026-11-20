package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AI 面试会话。
 */
@Data
@TableName("interview_sessions")
public class InterviewSession {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private String clientSessionKey;
    private Long subjectId;
    private String difficulty;
    private Integer questionCount;
    private Integer recordingConsent;
    private LocalDateTime recordingConsentAt;
    private String status;
    private LocalDate quotaDate;
    private LocalDateTime startedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime endedAt;
    private BigDecimal totalScore;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
