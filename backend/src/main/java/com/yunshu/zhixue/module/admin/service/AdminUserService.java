package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.dto.AdminUserCreateRequest;
import com.yunshu.zhixue.module.admin.dto.AdminUserPasswordRequest;
import com.yunshu.zhixue.module.admin.dto.AdminUserStatusRequest;
import com.yunshu.zhixue.module.admin.dto.AdminUserUpdateRequest;
import com.yunshu.zhixue.module.admin.entity.AdminUser;
import com.yunshu.zhixue.module.admin.entity.Role;
import com.yunshu.zhixue.module.admin.mapper.AdminUserMapper;
import com.yunshu.zhixue.module.admin.mapper.RoleMapper;
import com.yunshu.zhixue.module.admin.vo.AdminUserVO;
import com.yunshu.zhixue.security.AuthContext;
import com.yunshu.zhixue.security.SessionManager;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 后台账号管理（A01）。
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;
    private final SessionManager sessionManager;
    private final OperationLogService operationLogService;

    public PageResult<AdminUserVO> list(String keyword, String status, Long roleId, long page, long pageSize) {
        LambdaQueryWrapper<AdminUser> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            wrapper.and(w -> w.like(AdminUser::getUsername, value).or().like(AdminUser::getDisplayName, value));
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(AdminUser::getStatus, status.trim());
        }
        if (roleId != null) {
            wrapper.eq(AdminUser::getRoleId, roleId);
        }
        wrapper.orderByDesc(AdminUser::getCreatedAt);
        Page<AdminUser> result = adminUserMapper.selectPage(new Page<>(page, pageSize), wrapper);

        Set<Long> roleIds = result.getRecords().stream().map(AdminUser::getRoleId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Role> roles = roleIds.isEmpty() ? Map.of()
                : roleMapper.selectBatchIds(roleIds).stream()
                        .collect(Collectors.toMap(Role::getId, r -> r));
        return PageResult.from(result, user -> toVO(user, roles.get(user.getRoleId())));
    }

    @Transactional
    public AdminUserVO create(AdminUserCreateRequest request, HttpServletRequest servletRequest) {
        String username = request.getUsername().trim();
        Long exists = adminUserMapper.selectCount(
                new LambdaQueryWrapper<AdminUser>().eq(AdminUser::getUsername, username));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.ADMIN_USERNAME_EXISTS);
        }
        Role role = requireRole(request.getRoleId());
        validatePassword(request.getPassword());

        AdminUser admin = new AdminUser();
        admin.setUsername(username);
        admin.setDisplayName(request.getDisplayName().trim());
        admin.setRoleId(role.getId());
        admin.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        admin.setStatus("active");
        admin.setFailedLoginAttempts(0);
        adminUserMapper.insert(admin);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("username", username);
        detail.put("display_name", admin.getDisplayName());
        detail.put("role_code", role.getCode());
        operationLogService.record("admin_user.create", "admin_user", String.valueOf(admin.getId()),
                "success", detail, servletRequest);

        return toVO(admin, role);
    }

    @Transactional
    public AdminUserVO update(Long adminUserId, AdminUserUpdateRequest request, HttpServletRequest servletRequest) {
        AdminUser admin = requireAdmin(adminUserId);
        Role role = requireRole(request.getRoleId());
        Long currentId = AuthContext.currentId();
        if (Objects.equals(currentId, adminUserId) && !Objects.equals(admin.getRoleId(), request.getRoleId())) {
            throw new BizException(ErrorCode.ADMIN_SELF_ROLE_CHANGE_FORBIDDEN);
        }

        String beforeDisplayName = admin.getDisplayName();
        Long beforeRoleId = admin.getRoleId();
        admin.setDisplayName(request.getDisplayName().trim());
        admin.setRoleId(request.getRoleId());
        adminUserMapper.updateById(admin);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("before_display_name", beforeDisplayName);
        detail.put("after_display_name", admin.getDisplayName());
        detail.put("before_role_id", String.valueOf(beforeRoleId));
        detail.put("after_role_id", String.valueOf(admin.getRoleId()));
        operationLogService.record("admin_user.update", "admin_user", String.valueOf(adminUserId),
                "success", detail, servletRequest);

        return toVO(admin, role);
    }

    @Transactional
    public AdminUserVO updateStatus(Long adminUserId, AdminUserStatusRequest request,
                                    HttpServletRequest servletRequest) {
        AdminUser admin = requireAdmin(adminUserId);
        String target = request.getStatus() == null ? "" : request.getStatus().trim();
        if (!"active".equals(target) && !"disabled".equals(target)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "状态只能为 active 或 disabled");
        }
        if ("disabled".equals(target) && Objects.equals(AuthContext.currentId(), adminUserId)) {
            throw new BizException(ErrorCode.ADMIN_SELF_DISABLE_FORBIDDEN);
        }
        Role role = roleMapper.selectById(admin.getRoleId());
        if ("disabled".equals(target) && role != null && "super_admin".equals(role.getCode())) {
            Long otherActive = adminUserMapper.selectCount(new LambdaQueryWrapper<AdminUser>()
                    .eq(AdminUser::getRoleId, role.getId())
                    .eq(AdminUser::getStatus, "active")
                    .ne(AdminUser::getId, adminUserId));
            if (otherActive == null || otherActive == 0) {
                throw new BizException(ErrorCode.ADMIN_LAST_SUPER_ADMIN_FORBIDDEN);
            }
        }
        String before = admin.getStatus();
        if (target.equals(before)) {
            return toVO(admin, role);
        }
        admin.setStatus(target);
        adminUserMapper.updateById(admin);
        if ("disabled".equals(target)) {
            sessionManager.deleteAllForAdmin(adminUserId);
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("before", before);
        detail.put("after", target);
        operationLogService.record("admin_user.status", "admin_user", String.valueOf(adminUserId),
                "success", detail, servletRequest);

        return toVO(admin, role);
    }

    @Transactional
    public Map<String, Object> resetPassword(Long adminUserId, AdminUserPasswordRequest request,
                                             HttpServletRequest servletRequest) {
        AdminUser admin = requireAdmin(adminUserId);
        validatePassword(request.getNewPassword());
        admin.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        adminUserMapper.updateById(admin);
        sessionManager.deleteAllForAdmin(adminUserId);

        operationLogService.record("admin_user.password_reset", "admin_user", String.valueOf(adminUserId),
                "success", Map.of("username", admin.getUsername()), servletRequest);

        return Map.of("password_updated_at", Instant.now());
    }

    private AdminUser requireAdmin(Long id) {
        AdminUser admin = adminUserMapper.selectById(id);
        if (admin == null) {
            throw new BizException(ErrorCode.ADMIN_USER_NOT_FOUND);
        }
        return admin;
    }

    private Role requireRole(Long roleId) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BizException(ErrorCode.ROLE_NOT_FOUND);
        }
        return role;
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 32
                || !password.matches(".*[A-Za-z].*") || !password.matches(".*\\d.*")) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "密码需 8—32 位，且同时包含字母和数字");
        }
    }

    private AdminUserVO toVO(AdminUser admin, Role role) {
        return new AdminUserVO(
                String.valueOf(admin.getId()),
                admin.getUsername(),
                admin.getDisplayName(),
                admin.getRoleId() == null ? null : String.valueOf(admin.getRoleId()),
                role == null ? null : role.getCode(),
                role == null ? null : role.getName(),
                admin.getStatus(),
                admin.getFailedLoginAttempts(),
                toInstant(admin.getLockedUntil()),
                toInstant(admin.getLastLoginAt()),
                toInstant(admin.getCreatedAt())
        );
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
