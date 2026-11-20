package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PasswordResetConfirmRequest {

    @NotBlank(message = "重置令牌不能为空")
    private String resetToken;

    @NotBlank(message = "请输入新密码")
    private String newPassword;
}
