package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.student.dto.AccountCancellationRevokeRequest;
import com.yunshu.zhixue.module.student.service.StudentAccountSecurityService;
import com.yunshu.zhixue.module.student.vo.AccountCancellationVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 注销冷静期内撤销注销（公开接口，手机号 + 短信验证码）。
 */
@RestController
@RequestMapping("/api/v1/public/account-cancellation")
@RequiredArgsConstructor
public class PublicAccountCancellationController {

    private final StudentAccountSecurityService accountSecurityService;

    @PostMapping("/revoke")
    public ApiResult<AccountCancellationVO> revoke(
            @Valid @RequestBody AccountCancellationRevokeRequest request) {
        return ApiResult.ok(accountSecurityService.revokeCancellation(request));
    }
}
