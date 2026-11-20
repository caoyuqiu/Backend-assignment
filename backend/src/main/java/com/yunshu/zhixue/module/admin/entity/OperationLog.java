package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 后台操作日志（对应 operation_logs 表）。detail 为 JSON 列，按 Map 读写。
 */
@Data
@TableName(value = "operation_logs", autoResultMap = true)
public class OperationLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long adminUserId;
    private String adminRoleCode;
    private String actionType;
    private String objectType;
    private String objectId;
    private String result;
    private String ip;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> detail;

    private LocalDateTime createdAt;
}
