package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class OAuthBindPhoneRequest {

    @NotBlank(message = "bind_ticket 不能为空")
    private String bindTicket;

    @NotBlank(message = "请输入手机号")
    private String phone;

    @NotBlank(message = "请输入短信验证码")
    private String smsCode;

    private String password;
    private String nickname;
    private Boolean termsAgreed;
    private Boolean ageConfirmed;
}
