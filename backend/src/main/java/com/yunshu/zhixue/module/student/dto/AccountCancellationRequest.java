package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AccountCancellationRequest {

    @NotBlank(message = "请输入密码")
    private String password;

    @NotBlank(message = "请输入 CANCEL 确认")
    private String confirmation;
}
