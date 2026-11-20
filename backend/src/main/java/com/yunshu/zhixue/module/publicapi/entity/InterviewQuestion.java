package com.yunshu.zhixue.module.publicapi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 面试题目（对应 interview_questions 表）。
 */
@Data
@TableName("interview_questions")
public class InterviewQuestion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long subjectId;
    private String difficulty;
    private Long dimensionId;
    private String stem;
    private String referencePoints;
    private String status;
    private String sourceType;
    private Long sourceDraftId;
    private String reviewRemark;
    private Long createdBy;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
