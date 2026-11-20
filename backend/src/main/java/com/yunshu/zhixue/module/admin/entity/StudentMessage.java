package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学员站内消息（对应 student_messages 表）。
 */
@Data
@TableName("student_messages")
public class StudentMessage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private String messageType;
    private String title;
    private String content;
    private String relatedType;
    private Long relatedId;
    private Integer isRead;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
