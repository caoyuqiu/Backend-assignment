package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 学员启用/禁用请求。
 */
@Data
public class StudentStatusRequest {

    @NotBlank(message = "请选择状态")
    private String status;

    private String disabledReason;
}
