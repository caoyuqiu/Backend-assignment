package com.yunshu.zhixue.module.publicapi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学科阶段（对应 stages 表）。
 */
@Data
@TableName("stages")
public class Stage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long subjectId;
    private String name;
    private String description;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
