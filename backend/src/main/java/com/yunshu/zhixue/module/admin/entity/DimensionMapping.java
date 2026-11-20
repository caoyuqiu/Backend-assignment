package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 能力维度到推荐课程/阶段的映射（对应 dimension_mappings 表）。
 */
@Data
@TableName("dimension_mappings")
public class DimensionMapping {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long dimensionId;
    private String targetType;
    private Long targetId;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
