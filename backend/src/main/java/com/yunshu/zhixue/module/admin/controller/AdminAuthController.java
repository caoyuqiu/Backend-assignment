package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.captcha.CaptchaService;
import com.yunshu.zhixue.common.captcha.CaptchaVO;
import com.yunshu.zhixue.module.admin.dto.AdminLoginRequest;
import com.yunshu.zhixue.module.admin.service.AdminAuthService;
import com.yunshu.zhixue.module.admin.vo.AdminSessionVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理端认证接口（A01）。登录与验证码为公开接口，不要求会话；
 * 会话查询与退出要求后台登录态，退出还需通过 CSRF 校验。
 */
@RestController
@RequestMapping("/api/v1/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminAuthService adminAuthService;
    private final CaptchaService captchaService;

    @GetMapping("/captcha")
    public ApiResult<CaptchaVO> captcha() {
        return ApiResult.ok(captchaService.generate());
    }

    @PostMapping("/login")
    public ApiResult<AdminSessionVO> login(@Valid @RequestBody AdminLoginRequest request,
                                           HttpServletRequest servletRequest,
                                           HttpServletResponse response) {
        return ApiResult.ok(adminAuthService.login(request, servletRequest, response));
    }

    @GetMapping("/session")
    public ApiResult<AdminSessionVO> session(HttpServletRequest request) {
        return ApiResult.ok(adminAuthService.currentSession(request));
    }

    @PostMapping("/logout")
    public ApiResult<Map<String, Object>> logout(HttpServletRequest request, HttpServletResponse response) {
        adminAuthService.logout(request, response);
        return ApiResult.ok(Map.of("logged_out", true));
    }
}
