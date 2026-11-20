package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.student.dto.PasswordResetConfirmRequest;
import com.yunshu.zhixue.module.student.dto.PasswordResetVerifyRequest;
import com.yunshu.zhixue.module.student.dto.SmsCodeRequest;
import com.yunshu.zhixue.module.student.dto.StudentLoginRequest;
import com.yunshu.zhixue.module.student.dto.StudentRegisterRequest;
import com.yunshu.zhixue.module.student.dto.StudentSmsLoginRequest;
import com.yunshu.zhixue.module.student.service.SmsCodeService;
import com.yunshu.zhixue.module.student.service.StudentAuthService;
import com.yunshu.zhixue.module.student.vo.PasswordResetTokenVO;
import com.yunshu.zhixue.module.student.vo.SmsCodeVO;
import com.yunshu.zhixue.module.student.vo.StudentAuthVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 学员端公开认证接口（C01）：短信验证码、注册、密码登录。
 */
@RestController
@RequestMapping("/api/v1/public/auth")
@RequiredArgsConstructor
public class StudentPublicAuthController {

    private final SmsCodeService smsCodeService;
    private final StudentAuthService studentAuthService;

    @PostMapping("/sms-codes")
    public ApiResult<SmsCodeVO> sendSmsCode(@Valid @RequestBody SmsCodeRequest request,
                                            HttpServletRequest servletRequest) {
        return ApiResult.ok(smsCodeService.send(request, servletRequest));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<StudentAuthVO> register(@Valid @RequestBody StudentRegisterRequest request,
                                             HttpServletRequest servletRequest,
                                             HttpServletResponse response) {
        return ApiResult.ok(studentAuthService.register(request, servletRequest, response));
    }

    @PostMapping("/login/password")
    public ApiResult<StudentAuthVO> loginPassword(@Valid @RequestBody StudentLoginRequest request,
                                                  HttpServletRequest servletRequest,
                                                  HttpServletResponse response) {
        return ApiResult.ok(studentAuthService.loginPassword(request, servletRequest, response));
    }

    @PostMapping("/login/sms")
    public ApiResult<StudentAuthVO> loginSms(@Valid @RequestBody StudentSmsLoginRequest request,
                                             HttpServletRequest servletRequest,
                                             HttpServletResponse response) {
        return ApiResult.ok(studentAuthService.loginSms(request, servletRequest, response));
    }

    @PostMapping("/password-reset/verify")
    public ApiResult<PasswordResetTokenVO> verifyPasswordReset(
            @Valid @RequestBody PasswordResetVerifyRequest request) {
        return ApiResult.ok(studentAuthService.verifyPasswordReset(request));
    }

    @PostMapping("/password-reset/confirm")
    public ApiResult<Map<String, Object>> confirmPasswordReset(
            @Valid @RequestBody PasswordResetConfirmRequest request) {
        return ApiResult.ok(studentAuthService.confirmPasswordReset(request));
    }
}
