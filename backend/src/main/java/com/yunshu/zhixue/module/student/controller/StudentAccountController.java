package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.student.dto.AccountCancellationRequest;
import com.yunshu.zhixue.module.student.service.StudentAccountSecurityService;
import com.yunshu.zhixue.module.student.vo.AccountCancellationVO;
import com.yunshu.zhixue.security.AuthContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员账号注销（C10）。
 */
@RestController
@RequestMapping("/api/v1/student/account")
@RequiredArgsConstructor
public class StudentAccountController {

    private final StudentAccountSecurityService accountSecurityService;

    @PostMapping("/cancellation")
    public ApiResult<AccountCancellationVO> requestCancellation(
            @Valid @RequestBody AccountCancellationRequest request) {
        return ApiResult.ok(accountSecurityService.requestCancellation(
                AuthContext.currentId(), request));
    }
}
