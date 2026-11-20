package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 简答申诉（对应 appeals 表）。
 */
@Data
@TableName("appeals")
public class Appeal {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private Long shortAnswerGradingId;
    private Long questionId;
    private String reason;
    private String status;
    private BigDecimal originalScore;
    private Integer originalIsCorrect;
    private BigDecimal revisedScore;
    private Integer revisedIsCorrect;
    private Long reviewerId;
    private String reviewComment;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
