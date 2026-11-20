package com.yunshu.zhixue.module.student.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 找回密码短时令牌。
 */
@Data
@TableName("student_password_reset_tokens")
public class StudentPasswordResetToken {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private String tokenHash;
    private LocalDateTime expiresAt;
    private LocalDateTime usedAt;
    private LocalDateTime createdAt;
}
