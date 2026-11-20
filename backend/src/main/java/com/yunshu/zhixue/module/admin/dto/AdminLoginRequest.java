package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 后台登录请求。JSON 字段名为 snake_case（captcha_id），由全局 Jackson 策略映射。
 */
@Data
public class AdminLoginRequest {

    @NotBlank(message = "请输入账号")
    private String username;

    @NotBlank(message = "请输入密码")
    private String password;

    @NotBlank(message = "验证码标识缺失，请刷新验证码")
    private String captchaId;

    @NotBlank(message = "请输入验证码")
    private String captcha;
}
