package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.RolePermissionUpdateRequest;
import com.yunshu.zhixue.module.admin.entity.Permission;
import com.yunshu.zhixue.module.admin.entity.Role;
import com.yunshu.zhixue.module.admin.entity.RolePermission;
import com.yunshu.zhixue.module.admin.mapper.PermissionMapper;
import com.yunshu.zhixue.module.admin.mapper.RoleMapper;
import com.yunshu.zhixue.module.admin.mapper.RolePermissionMapper;
import com.yunshu.zhixue.module.admin.vo.PermissionVO;
import com.yunshu.zhixue.module.admin.vo.RoleVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 角色与权限（A01）：3 个内置角色，25 个固定权限点。
 */
@Service
@RequiredArgsConstructor
public class RoleService {

    private final RoleMapper roleMapper;
    private final PermissionMapper permissionMapper;
    private final RolePermissionMapper rolePermissionMapper;
    private final OperationLogService operationLogService;

    public List<RoleVO> listRoles() {
        List<Role> roles = roleMapper.selectList(new LambdaQueryWrapper<Role>().orderByAsc(Role::getId));
        List<Permission> permissions = allPermissions();
        Map<Long, List<Long>> rolePermissionIds = rolePermissionMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(RolePermission::getRoleId,
                        Collectors.mapping(RolePermission::getPermissionId, Collectors.toList())));
        return roles.stream()
                .map(role -> toVO(role, permissions, rolePermissionIds.get(role.getId())))
                .toList();
    }

    public RoleVO getRole(Long roleId) {
        Role role = requireRole(roleId);
        List<Permission> permissions = allPermissions();
        List<Long> permissionIds = rolePermissionMapper.selectList(
                        new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, roleId))
                .stream().map(RolePermission::getPermissionId).toList();
        return toVO(role, permissions, permissionIds);
    }

    public List<PermissionVO> listPermissions() {
        return allPermissions().stream().map(this::toPermissionVO).toList();
    }

    @Transactional
    public RoleVO updatePermissions(Long roleId, RolePermissionUpdateRequest request,
                                    HttpServletRequest servletRequest) {
        Role role = requireRole(roleId);
        if ("super_admin".equals(role.getCode())) {
            throw new BizException(ErrorCode.ROLE_SYSTEM_IMMUTABLE);
        }
        List<Permission> all = allPermissions();
        Map<String, Permission> byCode = all.stream()
                .collect(Collectors.toMap(Permission::getCode, Function.identity()));

        Set<String> requested = new LinkedHashSet<>(request.getPermissionCodes() == null
                ? List.of() : request.getPermissionCodes());
        List<Permission> selected = new ArrayList<>();
        for (String code : requested) {
            Permission permission = byCode.get(code);
            if (permission == null) {
                throw new BizException(ErrorCode.PERMISSION_NOT_FOUND);
            }
            selected.add(permission);
        }

        List<String> before = rolePermissionMapper.selectList(
                        new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, roleId))
                .stream()
                .map(link -> byCode.values().stream()
                        .filter(p -> p.getId().equals(link.getPermissionId()))
                        .findFirst().map(Permission::getCode).orElse(null))
                .filter(java.util.Objects::nonNull)
                .sorted()
                .toList();

        rolePermissionMapper.delete(new LambdaQueryWrapper<RolePermission>()
                .eq(RolePermission::getRoleId, roleId));
        for (Permission permission : selected) {
            RolePermission link = new RolePermission();
            link.setRoleId(roleId);
            link.setPermissionId(permission.getId());
            rolePermissionMapper.insert(link);
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("role_code", role.getCode());
        detail.put("before_codes", before);
        detail.put("after_codes", selected.stream().map(Permission::getCode).sorted().toList());
        operationLogService.record("role_permission.update", "role", String.valueOf(roleId),
                "success", detail, servletRequest);

        return toVO(role, all, selected.stream().map(Permission::getId).toList());
    }

    private List<Permission> allPermissions() {
        return permissionMapper.selectList(new LambdaQueryWrapper<Permission>()
                .orderByAsc(Permission::getSortOrder));
    }

    private Role requireRole(Long roleId) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BizException(ErrorCode.ROLE_NOT_FOUND);
        }
        return role;
    }

    private RoleVO toVO(Role role, List<Permission> all, List<Long> permissionIds) {
        List<PermissionVO> permissions;
        if ("super_admin".equals(role.getCode())) {
            permissions = all.stream().map(this::toPermissionVO).toList();
        } else {
            Set<Long> ids = permissionIds == null ? Set.of() : new LinkedHashSet<>(permissionIds);
            permissions = all.stream()
                    .filter(permission -> ids.contains(permission.getId()))
                    .map(this::toPermissionVO)
                    .toList();
        }
        return new RoleVO(
                String.valueOf(role.getId()),
                role.getCode(),
                role.getName(),
                role.getDescription(),
                role.getIsSystem(),
                permissions
        );
    }

    private PermissionVO toPermissionVO(Permission permission) {
        return new PermissionVO(
                String.valueOf(permission.getId()),
                permission.getCode(),
                permission.getName(),
                permission.getDescription(),
                permission.getSortOrder()
        );
    }
}
