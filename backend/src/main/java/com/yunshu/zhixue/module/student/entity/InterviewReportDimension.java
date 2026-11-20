package com.yunshu.zhixue.module.student.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 面试报告维度得分（对应 interview_report_dimensions 表）。
 */
@Data
@TableName("interview_report_dimensions")
public class InterviewReportDimension {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private Long dimensionId;
    private BigDecimal score;
    private Integer questionCount;
    private LocalDateTime createdAt;
}
