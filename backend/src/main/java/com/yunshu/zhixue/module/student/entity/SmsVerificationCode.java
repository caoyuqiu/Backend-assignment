package com.yunshu.zhixue.module.student.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 短信验证码（对应 sms_verification_codes 表）。
 */
@Data
@TableName("sms_verification_codes")
public class SmsVerificationCode {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String phone;
    private String scene;
    private String codeHash;
    private LocalDate requestDate;
    private LocalDateTime expiresAt;
    private Integer attemptCount;
    private LocalDateTime usedAt;
    private String ip;
    private LocalDateTime createdAt;
}
