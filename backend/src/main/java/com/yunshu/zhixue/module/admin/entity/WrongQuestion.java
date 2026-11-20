package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 错题本当前状态。
 */
@Data
@TableName("wrong_questions")
public class WrongQuestion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private Long questionId;
    private String status;
    private Integer wrongCount;
    private Integer consecutiveCorrectCount;
    private LocalDateTime lastWrongAt;
    private LocalDateTime lastCorrectAt;
    private LocalDateTime masteredAt;
    private LocalDateTime removedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
