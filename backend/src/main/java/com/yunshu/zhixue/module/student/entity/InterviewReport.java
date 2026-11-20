package com.yunshu.zhixue.module.student.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 面试报告（对应 interview_reports 表）。
 */
@Data
@TableName("interview_reports")
public class InterviewReport {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long interviewSessionId;
    private Long studentId;
    private Long subjectId;
    private String difficulty;
    private BigDecimal totalScore;
    private Integer dimensionCount;
    private String strengths;
    private String weaknesses;
    private String improvementSuggestions;
    private String abilitySuggestions;
    private LocalDateTime generatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
