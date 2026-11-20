package com.yunshu.zhixue.module.student.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学员账号完整字段（对应 students 表），供学员端认证与个人中心使用。
 */
@Data
@TableName("students")
public class StudentAccount {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String phone;
    private String passwordHash;
    private String nickname;
    private String status;
    private LocalDateTime phoneVerifiedAt;
    private LocalDateTime termsAgreedAt;
    private Integer ageConfirmed;
    private String recordingConsentStatus;
    private LocalDateTime recordingConsentUpdatedAt;
    private LocalDateTime passwordUpdatedAt;
    private Integer failedLoginAttempts;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime lockedUntil;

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
