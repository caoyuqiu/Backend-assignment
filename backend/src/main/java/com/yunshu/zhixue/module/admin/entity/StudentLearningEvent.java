package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学习活动事件（用于学习天数计算）。
 */
@Data
@TableName("student_learning_events")
public class StudentLearningEvent {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private String eventType;
    private Long relatedId;
    private LocalDateTime occurredAt;
}
