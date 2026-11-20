package com.yunshu.zhixue.module.student.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学员第三方账号绑定。
 */
@Data
@TableName("student_oauth_accounts")
public class StudentOAuthAccount {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private String provider;
    private String providerAccountId;
    private String providerUnionId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
