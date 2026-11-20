package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdminUserPasswordRequest {

    @NotBlank(message = "请输入新密码")
    @Size(min = 8, max = 32, message = "密码长度需为 8—32 位")
    private String newPassword;
}
