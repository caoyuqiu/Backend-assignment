package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.admin.dto.RolePermissionUpdateRequest;
import com.yunshu.zhixue.module.admin.service.RoleService;
import com.yunshu.zhixue.module.admin.vo.PermissionVO;
import com.yunshu.zhixue.module.admin.vo.RoleVO;
import com.yunshu.zhixue.security.PermissionCode;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色与权限接口（A01）。
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class RolePermissionController {

    private final RoleService roleService;

    @GetMapping("/roles")
    @RequirePermission(PermissionCode.ROLE_PERMISSION_MANAGE)
    public ApiResult<List<RoleVO>> roles() {
        return ApiResult.ok(roleService.listRoles());
    }

    @GetMapping("/roles/{roleId}")
    @RequirePermission(PermissionCode.ROLE_PERMISSION_MANAGE)
    public ApiResult<RoleVO> role(@PathVariable Long roleId) {
        return ApiResult.ok(roleService.getRole(roleId));
    }

    @PutMapping("/roles/{roleId}/permissions")
    @RequirePermission(PermissionCode.ROLE_PERMISSION_MANAGE)
    public ApiResult<RoleVO> updatePermissions(@PathVariable Long roleId,
                                               @Valid @RequestBody RolePermissionUpdateRequest request,
                                               HttpServletRequest servletRequest) {
        return ApiResult.ok(roleService.updatePermissions(roleId, request, servletRequest));
    }

    @GetMapping("/permissions")
    @RequirePermission(PermissionCode.ROLE_PERMISSION_MANAGE)
    public ApiResult<List<PermissionVO>> permissions() {
        return ApiResult.ok(roleService.listPermissions());
    }
}
