package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学习路线（对应 learning_routes 表）。
 */
@Data
@TableName("learning_routes")
public class LearningRoute {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long subjectId;
    private String name;
    private String difficulty;
    private String description;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
}
