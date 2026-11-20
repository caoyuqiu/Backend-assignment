package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.yunshu.zhixue.common.constant.ApiConstants;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.web.CookieUtils;
import com.yunshu.zhixue.module.student.dto.PasswordResetConfirmRequest;
import com.yunshu.zhixue.module.student.dto.PasswordResetVerifyRequest;
import com.yunshu.zhixue.module.student.dto.StudentLoginRequest;
import com.yunshu.zhixue.module.student.dto.StudentRegisterRequest;
import com.yunshu.zhixue.module.student.dto.StudentSmsLoginRequest;
import com.yunshu.zhixue.module.student.entity.StudentAccount;
import com.yunshu.zhixue.module.student.entity.StudentLoginLog;
import com.yunshu.zhixue.module.student.entity.StudentPasswordResetToken;
import com.yunshu.zhixue.module.student.mapper.StudentAccountMapper;
import com.yunshu.zhixue.module.student.mapper.StudentLoginLogMapper;
import com.yunshu.zhixue.module.student.mapper.StudentPasswordResetTokenMapper;
import com.yunshu.zhixue.module.student.vo.CsrfTokenVO;
import com.yunshu.zhixue.module.student.vo.PasswordResetTokenVO;
import com.yunshu.zhixue.module.student.vo.StudentAccountVO;
import com.yunshu.zhixue.module.student.vo.StudentAuthVO;
import com.yunshu.zhixue.security.AuthContext;
import com.yunshu.zhixue.security.CsrfSupport;
import com.yunshu.zhixue.security.SessionData;
import com.yunshu.zhixue.security.SessionManager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 学员端账号与认证（C01）：注册、密码登录、会话、退出。
 */
@Service
@RequiredArgsConstructor
public class StudentAuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(5);
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,32}$");

    private final StudentAccountMapper studentAccountMapper;
    private final StudentLoginLogMapper loginLogMapper;
    private final StudentPasswordResetTokenMapper resetTokenMapper;
    private final SmsCodeService smsCodeService;
    private final SessionManager sessionManager;
    private final CookieUtils cookieUtils;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public StudentAuthVO register(StudentRegisterRequest request, HttpServletRequest servletRequest,
                                  HttpServletResponse response) {
        if (!Boolean.TRUE.equals(request.getTermsAgreed())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请先同意用户协议与隐私政策");
        }
        if (!Boolean.TRUE.equals(request.getAgeConfirmed())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请确认已满 18 岁");
        }
        String password = request.getPassword();
        if (!PASSWORD_PATTERN.matcher(password).matches()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "密码需为 8—32 位，且至少包含字母和数字");
        }
        String phone = request.getPhone().trim();
        Long existing = studentAccountMapper.selectCount(new LambdaQueryWrapper<StudentAccount>()
                .eq(StudentAccount::getPhone, phone));
        if (existing != null && existing > 0) {
            throw new BizException(ErrorCode.AUTH_PHONE_ALREADY_REGISTERED);
        }
        smsCodeService.verify(phone, "register", request.getSmsCode());

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        StudentAccount student = new StudentAccount();
        student.setPhone(phone);
        student.setPasswordHash(passwordEncoder.encode(password));
        student.setNickname(resolveNickname(request.getNickname(), phone));
        student.setStatus("active");
        student.setPhoneVerifiedAt(now);
        student.setTermsAgreedAt(now);
        student.setAgeConfirmed(1);
        student.setRecordingConsentStatus("allowed");
        student.setPasswordUpdatedAt(now);
        student.setFailedLoginAttempts(0);
        student.setLastLoginAt(now);
        student.setCreatedAt(now);
        student.setUpdatedAt(now);
        studentAccountMapper.insert(student);

        writeLoginLog(student.getId(), "password", servletRequest, now);
        return createSession(student, response);
    }

    public StudentAuthVO loginPassword(StudentLoginRequest request, HttpServletRequest servletRequest,
                                       HttpServletResponse response) {
        String phone = request.getPhone().trim();
        StudentAccount student = studentAccountMapper.selectOne(new LambdaQueryWrapper<StudentAccount>()
                .eq(StudentAccount::getPhone, phone));
        if (student == null) {
            throw new BizException(ErrorCode.AUTH_INVALID_CREDENTIALS);
        }
        if (!"active".equals(student.getStatus())) {
            if ("cancelling".equals(student.getStatus())) {
                throw new BizException(ErrorCode.AUTH_ACCOUNT_CANCELLING);
            }
            throw new BizException(ErrorCode.AUTH_ACCOUNT_DISABLED);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (student.getLockedUntil() != null && student.getLockedUntil().isAfter(now)) {
            throw new BizException(ErrorCode.AUTH_ACCOUNT_LOCKED, "账号已锁定，请稍后再试",
                    Map.of("locked_until", student.getLockedUntil().toInstant(ZoneOffset.UTC)));
        }
        if (student.getLockedUntil() != null) {
            studentAccountMapper.update(null, new UpdateWrapper<StudentAccount>()
                    .eq("id", student.getId())
                    .set("locked_until", null)
                    .set("failed_login_attempts", 0));
            student.setLockedUntil(null);
            student.setFailedLoginAttempts(0);
        }
        if (!passwordEncoder.matches(request.getPassword(), student.getPasswordHash())) {
            int attempts = (student.getFailedLoginAttempts() == null ? 0 : student.getFailedLoginAttempts()) + 1;
            UpdateWrapper<StudentAccount> update = new UpdateWrapper<StudentAccount>()
                    .eq("id", student.getId())
                    .set("failed_login_attempts", attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                update.set("locked_until", now.plus(LOCK_DURATION));
            }
            studentAccountMapper.update(null, update);
            throw new BizException(ErrorCode.AUTH_INVALID_CREDENTIALS);
        }

        studentAccountMapper.update(null, new UpdateWrapper<StudentAccount>()
                .eq("id", student.getId())
                .set("failed_login_attempts", 0)
                .set("locked_until", null)
                .set("last_login_at", now));
        student.setFailedLoginAttempts(0);
        student.setLockedUntil(null);
        student.setLastLoginAt(now);
        writeLoginLog(student.getId(), "password", servletRequest, now);
        return createSession(student, response);
    }

    @Transactional
    public StudentAuthVO loginSms(StudentSmsLoginRequest request, HttpServletRequest servletRequest,
                                  HttpServletResponse response) {
        String phone = request.getPhone().trim();
        StudentAccount student = studentAccountMapper.selectOne(new LambdaQueryWrapper<StudentAccount>()
                .eq(StudentAccount::getPhone, phone));
        if (student == null) {
            throw new BizException(ErrorCode.AUTH_INVALID_CREDENTIALS);
        }
        requireActive(student);
        smsCodeService.verify(phone, "login", request.getSmsCode());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        studentAccountMapper.update(null, new UpdateWrapper<StudentAccount>()
                .eq("id", student.getId())
                .set("last_login_at", now)
                .set("failed_login_attempts", 0)
                .set("locked_until", null));
        student.setLastLoginAt(now);
        writeLoginLog(student.getId(), "sms", servletRequest, now);
        return createSession(student, response);
    }

    @Transactional
    public PasswordResetTokenVO verifyPasswordReset(PasswordResetVerifyRequest request) {
        String phone = request.getPhone().trim();
        StudentAccount student = studentAccountMapper.selectOne(new LambdaQueryWrapper<StudentAccount>()
                .eq(StudentAccount::getPhone, phone));
        if (student == null) {
            throw new BizException(ErrorCode.AUTH_SMS_CODE_INVALID);
        }
        requireActive(student);
        smsCodeService.verify(phone, "reset_password", request.getSmsCode());
        String rawToken = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime expiresAt = now.plusMinutes(15);
        StudentPasswordResetToken token = new StudentPasswordResetToken();
        token.setStudentId(student.getId());
        token.setTokenHash(sha256(rawToken));
        token.setExpiresAt(expiresAt);
        token.setCreatedAt(now);
        resetTokenMapper.insert(token);
        return new PasswordResetTokenVO(rawToken, expiresAt.toInstant(ZoneOffset.UTC));
    }

    @Transactional
    public Map<String, Object> confirmPasswordReset(PasswordResetConfirmRequest request) {
        StudentPasswordResetToken token = resetTokenMapper.selectOne(
                new LambdaQueryWrapper<StudentPasswordResetToken>()
                        .eq(StudentPasswordResetToken::getTokenHash, sha256(request.getResetToken()))
                        .isNull(StudentPasswordResetToken::getUsedAt)
                        .last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (token == null || token.getExpiresAt() == null || token.getExpiresAt().isBefore(now)) {
            throw new BizException(ErrorCode.AUTH_RESET_TOKEN_INVALID);
        }
        if (!PASSWORD_PATTERN.matcher(request.getNewPassword()).matches()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR,
                    "密码需为 8—32 位，且至少包含字母和数字");
        }
        studentAccountMapper.update(null, new UpdateWrapper<StudentAccount>()
                .eq("id", token.getStudentId())
                .set("password_hash", passwordEncoder.encode(request.getNewPassword()))
                .set("password_updated_at", now)
                .set("failed_login_attempts", 0)
                .set("locked_until", null));
        resetTokenMapper.update(null, new UpdateWrapper<StudentPasswordResetToken>()
                .eq("id", token.getId())
                .set("used_at", now));
        sessionManager.deleteAllForStudent(token.getStudentId(), null);
        return Map.of("reset", true);
    }

    /**
     * OAuth 校验成功后建立学员会话（登录日志类型 oauth）。
     */
    @Transactional
    public StudentAuthVO loginOAuth(StudentAccount student, HttpServletRequest servletRequest,
                                    HttpServletResponse response) {
        requireActive(student);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        studentAccountMapper.update(null, new UpdateWrapper<StudentAccount>()
                .eq("id", student.getId())
                .set("last_login_at", now)
                .set("failed_login_attempts", 0)
                .set("locked_until", null));
        student.setLastLoginAt(now);
        writeLoginLog(student.getId(), "oauth", servletRequest, now);
        return createSession(student, response);
    }

    public StudentAuthVO currentSession(HttpServletRequest request) {
        SessionData session = AuthContext.get();
        if (session == null) {
            throw new BizException(ErrorCode.UNAUTHENTICATED);
        }
        StudentAccount student = studentAccountMapper.selectById(session.id());
        if (student == null) {
            throw new BizException(ErrorCode.UNAUTHENTICATED);
        }
        String token = CookieUtils.get(request, ApiConstants.STUDENT_SESSION_COOKIE);
        Duration ttl = sessionManager.ttl(SessionData.TYPE_STUDENT, token);
        String csrfToken = CookieUtils.get(request, ApiConstants.STUDENT_CSRF_COOKIE);
        return new StudentAuthVO(toAccountVO(student), Instant.now().plus(ttl), csrfToken);
    }

    public Map<String, Object> logout(HttpServletRequest request, HttpServletResponse response) {
        String token = CookieUtils.get(request, ApiConstants.STUDENT_SESSION_COOKIE);
        sessionManager.delete(SessionData.TYPE_STUDENT, token);
        cookieUtils.clear(response, ApiConstants.STUDENT_SESSION_COOKIE, true);
        cookieUtils.clear(response, ApiConstants.STUDENT_CSRF_COOKIE, false);
        return Map.of("logged_out", true);
    }

    public CsrfTokenVO refreshCsrf(HttpServletResponse response) {
        Duration ttl = Duration.ofSeconds(ApiConstants.STUDENT_SESSION_TTL_SECONDS);
        String csrfToken = CsrfSupport.issueToken();
        cookieUtils.set(response, ApiConstants.STUDENT_CSRF_COOKIE, csrfToken, false, ttl);
        return new CsrfTokenVO(csrfToken, Instant.now().plus(ttl));
    }

    private void requireActive(StudentAccount student) {
        if (!"active".equals(student.getStatus())) {
            if ("cancelling".equals(student.getStatus())) {
                throw new BizException(ErrorCode.AUTH_ACCOUNT_CANCELLING);
            }
            throw new BizException(ErrorCode.AUTH_ACCOUNT_DISABLED);
        }
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(
                    (value == null ? "" : value).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("令牌哈希失败", e);
        }
    }

    private StudentAuthVO createSession(StudentAccount student, HttpServletResponse response) {
        Duration ttl = Duration.ofSeconds(ApiConstants.STUDENT_SESSION_TTL_SECONDS);
        String sessionToken = UUID.randomUUID().toString().replace("-", "");
        SessionData sessionData = new SessionData(student.getId(), SessionData.TYPE_STUDENT,
                null, List.of());
        sessionManager.saveStudent(sessionToken, sessionData, ttl);
        String csrfToken = CsrfSupport.issueToken();
        cookieUtils.set(response, ApiConstants.STUDENT_SESSION_COOKIE, sessionToken, true, ttl);
        cookieUtils.set(response, ApiConstants.STUDENT_CSRF_COOKIE, csrfToken, false, ttl);
        return new StudentAuthVO(toAccountVO(student), Instant.now().plus(ttl), csrfToken);
    }

    private void writeLoginLog(Long studentId, String loginType, HttpServletRequest request,
                               LocalDateTime loggedInAt) {
        StudentLoginLog log = new StudentLoginLog();
        log.setStudentId(studentId);
        log.setLoginType(loginType);
        String forwarded = request.getHeader("X-Forwarded-For");
        log.setIp(forwarded != null && !forwarded.isBlank()
                ? forwarded.split(",")[0].trim() : request.getRemoteAddr());
        String userAgent = request.getHeader("User-Agent");
        log.setUserAgent(userAgent == null ? null
                : userAgent.substring(0, Math.min(512, userAgent.length())));
        log.setLoggedInAt(loggedInAt);
        loginLogMapper.insert(log);
    }

    private StudentAccountVO toAccountVO(StudentAccount student) {
        return new StudentAccountVO(
                String.valueOf(student.getId()),
                maskPhone(student.getPhone()),
                student.getNickname(),
                student.getStatus(),
                student.getRecordingConsentStatus(),
                toInstant(student.getCreatedAt())
        );
    }

    private static String resolveNickname(String nickname, String phone) {
        if (nickname != null && !nickname.isBlank()) {
            return nickname.trim();
        }
        return "学员" + phone.substring(phone.length() - 4);
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
