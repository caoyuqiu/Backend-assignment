package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.student.dto.OAuthBindPhoneRequest;
import com.yunshu.zhixue.module.student.service.StudentOAuthService;
import com.yunshu.zhixue.module.student.vo.OAuthBindVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * C01 第三方 OAuth 登录（本地 mock 授权）。
 */
@RestController
@RequestMapping("/api/v1/public/auth/oauth")
@RequiredArgsConstructor
public class StudentOAuthController {

    private final StudentOAuthService oauthService;

    @GetMapping("/{provider}/authorize")
    public ResponseEntity<Void> authorize(
            @PathVariable String provider,
            @RequestParam(required = false) String redirect,
            @RequestParam(name = "mock_account", required = false) String mockAccount) {
        return oauthService.authorize(provider, redirect, mockAccount);
    }

    @GetMapping("/{provider}/callback")
    public ResponseEntity<Void> callback(
            @PathVariable String provider,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        return oauthService.callback(provider, code, state, servletRequest, servletResponse);
    }

    @PostMapping("/bind-phone")
    public ApiResult<OAuthBindVO> bindPhone(
            @Valid @RequestBody OAuthBindPhoneRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        return ApiResult.ok(oauthService.bindPhone(request, servletRequest, servletResponse));
    }
}
