package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StudentRegisterRequest {

    @NotBlank(message = "请输入手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请输入正确的中国大陆手机号")
    private String phone;

    @NotBlank(message = "请输入短信验证码")
    private String smsCode;

    @NotBlank(message = "请输入密码")
    @Size(min = 8, max = 32, message = "密码长度需为 8—32 位")
    private String password;

    @Size(max = 50, message = "昵称不能超过 50 字")
    private String nickname;

    private Boolean termsAgreed;

    private Boolean ageConfirmed;
}
