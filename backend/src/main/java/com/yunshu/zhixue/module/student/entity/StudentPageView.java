package com.yunshu.zhixue.module.student.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学员端页面访问 PV（对应 student_page_views 表）。
 */
@Data
@TableName("student_page_views")
public class StudentPageView {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private String visitorKey;
    private String pagePath;
    private String pageTitle;
    private String referrer;
    private String ip;
    private String userAgent;
    private LocalDateTime viewedAt;
    private LocalDateTime createdAt;
}
