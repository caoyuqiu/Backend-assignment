package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AdminUserStatusRequest {

    @NotBlank(message = "请选择状态")
    private String status;
}
