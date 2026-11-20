package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AccountCancellationRevokeRequest {

    @NotBlank(message = "请输入手机号")
    private String phone;

    @NotBlank(message = "请输入短信验证码")
    private String smsCode;
}
