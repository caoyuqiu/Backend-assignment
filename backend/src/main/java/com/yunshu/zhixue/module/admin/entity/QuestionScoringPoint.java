package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 简答题采分点（对应 question_scoring_points 表）。
 */
@Data
@TableName("question_scoring_points")
public class QuestionScoringPoint {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long questionId;
    private String content;
    private BigDecimal score;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
