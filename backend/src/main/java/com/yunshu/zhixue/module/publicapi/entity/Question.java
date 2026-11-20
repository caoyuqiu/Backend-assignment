package com.yunshu.zhixue.module.publicapi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 刷题题目（对应 questions 表）。
 */
@Data
@TableName("questions")
public class Question {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long stageId;
    private String questionType;
    private String difficulty;
    private Long dimensionId;
    private String stem;
    private String analysis;
    private String referenceAnswer;
    private BigDecimal fullScore;
    private BigDecimal passRatio;
    private String status;
    private String reviewRemark;
    private Long createdBy;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
