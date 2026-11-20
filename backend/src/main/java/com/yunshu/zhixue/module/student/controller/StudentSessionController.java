package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.student.service.StudentAuthService;
import com.yunshu.zhixue.module.student.vo.CsrfTokenVO;
import com.yunshu.zhixue.module.student.vo.StudentAuthVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 学员端会话接口（C01）。
 */
@RestController
@RequestMapping("/api/v1/student/auth")
@RequiredArgsConstructor
public class StudentSessionController {

    private final StudentAuthService studentAuthService;

    @GetMapping("/session")
    public ApiResult<StudentAuthVO> session(HttpServletRequest request) {
        return ApiResult.ok(studentAuthService.currentSession(request));
    }

    @PostMapping("/logout")
    public ApiResult<Map<String, Object>> logout(HttpServletRequest request,
                                                 HttpServletResponse response) {
        return ApiResult.ok(studentAuthService.logout(request, response));
    }

    @GetMapping("/csrf")
    public ApiResult<CsrfTokenVO> csrf(HttpServletResponse response) {
        return ApiResult.ok(studentAuthService.refreshCsrf(response));
    }
}
