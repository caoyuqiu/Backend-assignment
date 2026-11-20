package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学员账号（对应 students 表）。管理端仅使用展示与状态相关字段，不加载密码哈希。
 */
@Data
@TableName("students")
public class Student {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String phone;
    private String nickname;
    private String status;
    private String recordingConsentStatus;
    private LocalDateTime lastLoginAt;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime disabledAt;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String disabledReason;
    private LocalDateTime cancelRequestedAt;
    private LocalDateTime cancelEffectiveAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
