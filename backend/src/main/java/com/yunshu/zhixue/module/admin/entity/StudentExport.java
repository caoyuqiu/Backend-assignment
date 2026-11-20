package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学员导出申请（对应 student_export_requests 表）。
 */
@Data
@TableName("student_export_requests")
public class StudentExport {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String exportType;
    private String status;
    private Long requestedBy;
    private Long approvedBy;
    private String purpose;
    private String filters;
    private String fieldScope;
    private String filePath;
    private LocalDateTime fileExpiresAt;
    private Integer downloadCount;
    private LocalDateTime lastDownloadedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
