package com.yunshu.zhixue.module.student.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学员登录日志（对应 student_login_logs 表）。
 */
@Data
@TableName("student_login_logs")
public class StudentLoginLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private String loginType;
    private String ip;
    private String userAgent;
    private LocalDateTime loggedInAt;
    private LocalDateTime createdAt;
}
