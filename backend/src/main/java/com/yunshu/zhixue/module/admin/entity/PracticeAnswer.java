package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 练习逐题作答与判分明细（对应 practice_answers 表）。
 */
@Data
@TableName("practice_answers")
public class PracticeAnswer {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long practiceSessionId;
    private Long questionId;
    private Integer questionOrder;
    private String questionType;
    private Long dimensionId;
    private String questionSnapshot;
    private String studentAnswer;
    private Integer isCorrect;
    private BigDecimal score;
    private BigDecimal fullScore;
    private BigDecimal passRatio;
    private String gradingStatus;
    private Long shortAnswerGradingId;
    private String aiComment;
    private String hitPoints;
    private LocalDateTime answeredAt;
    private LocalDateTime gradedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
