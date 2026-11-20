package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yunshu.zhixue.common.captcha.CaptchaService;
import com.yunshu.zhixue.common.constant.ApiConstants;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.web.CookieUtils;
import com.yunshu.zhixue.module.admin.dto.AdminLoginRequest;
import com.yunshu.zhixue.module.admin.entity.AdminUser;
import com.yunshu.zhixue.module.admin.entity.Permission;
import com.yunshu.zhixue.module.admin.entity.Role;
import com.yunshu.zhixue.module.admin.entity.RolePermission;
import com.yunshu.zhixue.module.admin.mapper.AdminUserMapper;
import com.yunshu.zhixue.module.admin.mapper.PermissionMapper;
import com.yunshu.zhixue.module.admin.mapper.RoleMapper;
import com.yunshu.zhixue.module.admin.mapper.RolePermissionMapper;
import com.yunshu.zhixue.module.admin.vo.AdminInfoVO;
import com.yunshu.zhixue.module.admin.vo.AdminSessionVO;
import com.yunshu.zhixue.security.AuthContext;
import com.yunshu.zhixue.security.CsrfSupport;
import com.yunshu.zhixue.security.SessionData;
import com.yunshu.zhixue.security.SessionManager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 后台认证：登录（验证码 + 密码 + 锁定策略）、会话查询、退出。
 */
@Service
@RequiredArgsConstructor
public class AdminAuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(5);

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final PermissionMapper permissionMapper;
    private final RolePermissionMapper rolePermissionMapper;
    private final SessionManager sessionManager;
    private final CaptchaService captchaService;
    private final PasswordEncoder passwordEncoder;
    private final CookieUtils cookieUtils;
    private final OperationLogService operationLogService;

    public AdminSessionVO login(AdminLoginRequest request, HttpServletRequest servletRequest,
                                HttpServletResponse response) {
        captchaService.verify(request.getCaptchaId(), request.getCaptcha());
        String ip = operationLogService.clientIp(servletRequest);

        AdminUser admin = adminUserMapper.selectOne(new LambdaQueryWrapper<AdminUser>()
                .eq(AdminUser::getUsername, request.getUsername().trim()));
        if (admin == null) {
            logLoginFailure(null, request.getUsername(), "invalid_credentials", ip);
            throw new BizException(ErrorCode.AUTH_INVALID_CREDENTIALS);
        }
        if (!"active".equals(admin.getStatus())) {
            logLoginFailure(admin.getId(), admin.getUsername(), "disabled", ip);
            throw new BizException(ErrorCode.ADMIN_ACCOUNT_DISABLED);
        }

        Instant now = Instant.now();
        if (admin.getLockedUntil() != null) {
            Instant lockedUntil = admin.getLockedUntil().toInstant(ZoneOffset.UTC);
            if (lockedUntil.isAfter(now)) {
                logLoginFailure(admin.getId(), admin.getUsername(), "locked", ip);
                throw new BizException(ErrorCode.ADMIN_ACCOUNT_LOCKED, "账号已锁定，请稍后再试",
                        Map.of("locked_until", lockedUntil));
            }
            admin.setLockedUntil(null);
            admin.setFailedLoginAttempts(0);
        }

        if (!passwordEncoder.matches(request.getPassword(), admin.getPasswordHash())) {
            int attempts = (admin.getFailedLoginAttempts() == null ? 0 : admin.getFailedLoginAttempts()) + 1;
            admin.setFailedLoginAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                admin.setLockedUntil(LocalDateTime.now(ZoneOffset.UTC).plus(LOCK_DURATION));
            }
            adminUserMapper.updateById(admin);
            logLoginFailure(admin.getId(), admin.getUsername(), "invalid_credentials", ip);
            throw new BizException(ErrorCode.AUTH_INVALID_CREDENTIALS);
        }

        admin.setFailedLoginAttempts(0);
        admin.setLockedUntil(null);
        admin.setLastLoginAt(LocalDateTime.now(ZoneOffset.UTC));
        adminUserMapper.updateById(admin);

        Role role = roleMapper.selectById(admin.getRoleId());
        List<String> permissions = loadPermissions(role);

        Duration ttl = Duration.ofSeconds(ApiConstants.ADMIN_SESSION_TTL_SECONDS);
        String sessionToken = UUID.randomUUID().toString().replace("-", "");
        SessionData sessionData = new SessionData(admin.getId(), SessionData.TYPE_ADMIN,
                role == null ? null : role.getCode(), permissions);
        sessionManager.saveAdmin(sessionToken, sessionData, ttl);

        String csrfToken = CsrfSupport.issueToken();
        cookieUtils.set(response, ApiConstants.ADMIN_SESSION_COOKIE, sessionToken, true, ttl);
        cookieUtils.set(response, ApiConstants.ADMIN_CSRF_COOKIE, csrfToken, false, ttl);

        operationLogService.record(admin.getId(), role == null ? null : role.getCode(),
                "admin.login", "admin_user", String.valueOf(admin.getId()), "success",
                Map.of("username", admin.getUsername()), ip);

        return new AdminSessionVO(toInfo(admin, role), permissions, now.plus(ttl), csrfToken);
    }

    public AdminSessionVO currentSession(HttpServletRequest request) {
        SessionData session = AuthContext.get();
        if (session == null) {
            throw new BizException(ErrorCode.UNAUTHENTICATED);
        }
        AdminUser admin = adminUserMapper.selectById(session.id());
        if (admin == null) {
            throw new BizException(ErrorCode.UNAUTHENTICATED);
        }
        Role role = roleMapper.selectById(admin.getRoleId());
        String token = CookieUtils.get(request, ApiConstants.ADMIN_SESSION_COOKIE);
        Duration ttl = sessionManager.ttl(SessionData.TYPE_ADMIN, token);
        String csrfToken = CookieUtils.get(request, ApiConstants.ADMIN_CSRF_COOKIE);
        List<String> permissions = session.permissions() == null ? List.of() : session.permissions();
        return new AdminSessionVO(toInfo(admin, role), permissions, Instant.now().plus(ttl), csrfToken);
    }

    public void logout(HttpServletRequest request, HttpServletResponse response) {
        SessionData session = AuthContext.get();
        String token = CookieUtils.get(request, ApiConstants.ADMIN_SESSION_COOKIE);
        sessionManager.delete(SessionData.TYPE_ADMIN, token);
        cookieUtils.clear(response, ApiConstants.ADMIN_SESSION_COOKIE, true);
        cookieUtils.clear(response, ApiConstants.ADMIN_CSRF_COOKIE, false);
        if (session != null) {
            operationLogService.record("admin.logout", "admin_user", String.valueOf(session.id()),
                    "success", Map.of("admin_user_id", String.valueOf(session.id())), request);
        }
    }

    private void logLoginFailure(Long adminUserId, String username, String reason, String ip) {
        operationLogService.record(adminUserId, null, "admin.login", "admin_user",
                adminUserId == null ? null : String.valueOf(adminUserId), "failure",
                Map.of("username", username, "reason", reason), ip);
    }

    private List<String> loadPermissions(Role role) {
        if (role == null) {
            return List.of();
        }
        if ("super_admin".equals(role.getCode())) {
            return permissionMapper.selectList(new LambdaQueryWrapper<Permission>()
                            .orderByAsc(Permission::getSortOrder))
                    .stream().map(Permission::getCode).toList();
        }
        List<RolePermission> links = rolePermissionMapper.selectList(
                new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, role.getId()));
        if (links.isEmpty()) {
            return List.of();
        }
        List<Long> permissionIds = links.stream().map(RolePermission::getPermissionId).toList();
        return permissionMapper.selectBatchIds(permissionIds).stream()
                .sorted(Comparator.comparing(Permission::getSortOrder))
                .map(Permission::getCode)
                .toList();
    }

    private AdminInfoVO toInfo(AdminUser admin, Role role) {
        return new AdminInfoVO(
                String.valueOf(admin.getId()),
                admin.getUsername(),
                admin.getDisplayName(),
                admin.getRoleId() == null ? null : String.valueOf(admin.getRoleId()),
                role == null ? null : role.getCode(),
                role == null ? null : role.getName()
        );
    }
}
