package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 简答逐题判分记录（对应 short_answer_gradings 表）。
 */
@Data
@TableName("short_answer_gradings")
public class ShortAnswerGrading {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private Long questionId;
    private String clientSessionKey;
    private String answerText;
    private BigDecimal score;
    private BigDecimal fullScore;
    private BigDecimal passRatio;
    private Integer isCorrect;
    private String gradingStatus;
    private Integer quotaConsumed;
    private String aiComment;
    private String hitPoints;
    private LocalDate quotaDate;
    private LocalDateTime gradedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
