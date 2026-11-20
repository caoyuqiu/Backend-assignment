package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.admin.dto.AdminUserCreateRequest;
import com.yunshu.zhixue.module.admin.dto.AdminUserPasswordRequest;
import com.yunshu.zhixue.module.admin.dto.AdminUserStatusRequest;
import com.yunshu.zhixue.module.admin.dto.AdminUserUpdateRequest;
import com.yunshu.zhixue.module.admin.service.AdminUserService;
import com.yunshu.zhixue.module.admin.vo.AdminUserVO;
import com.yunshu.zhixue.security.PermissionCode;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 后台账号管理接口（A01）。
 */
@RestController
@RequestMapping("/api/v1/admin/admin-users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    @RequirePermission(PermissionCode.ADMIN_USER_MANAGE)
    public ApiResult<PageResult<AdminUserVO>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(name = "role_id", required = false) Long roleId,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(adminUserService.list(keyword, status, roleId, page, pageSize));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(PermissionCode.ADMIN_USER_MANAGE)
    public ApiResult<AdminUserVO> create(@Valid @RequestBody AdminUserCreateRequest request,
                                         HttpServletRequest servletRequest) {
        return ApiResult.ok(adminUserService.create(request, servletRequest));
    }

    @PutMapping("/{adminUserId}")
    @RequirePermission(PermissionCode.ADMIN_USER_MANAGE)
    public ApiResult<AdminUserVO> update(@PathVariable Long adminUserId,
                                         @Valid @RequestBody AdminUserUpdateRequest request,
                                         HttpServletRequest servletRequest) {
        return ApiResult.ok(adminUserService.update(adminUserId, request, servletRequest));
    }

    @PatchMapping("/{adminUserId}/status")
    @RequirePermission(PermissionCode.ADMIN_USER_MANAGE)
    public ApiResult<AdminUserVO> updateStatus(@PathVariable Long adminUserId,
                                               @Valid @RequestBody AdminUserStatusRequest request,
                                               HttpServletRequest servletRequest) {
        return ApiResult.ok(adminUserService.updateStatus(adminUserId, request, servletRequest));
    }

    @PutMapping("/{adminUserId}/password")
    @RequirePermission(PermissionCode.ADMIN_USER_MANAGE)
    public ApiResult<Map<String, Object>> resetPassword(@PathVariable Long adminUserId,
                                                        @Valid @RequestBody AdminUserPasswordRequest request,
                                                        HttpServletRequest servletRequest) {
        return ApiResult.ok(adminUserService.resetPassword(adminUserId, request, servletRequest));
    }
}
