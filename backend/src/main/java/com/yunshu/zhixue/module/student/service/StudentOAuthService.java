package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.student.dto.OAuthBindPhoneRequest;
import com.yunshu.zhixue.module.student.entity.StudentAccount;
import com.yunshu.zhixue.module.student.entity.StudentOAuthAccount;
import com.yunshu.zhixue.module.student.mapper.StudentAccountMapper;
import com.yunshu.zhixue.module.student.mapper.StudentOAuthAccountMapper;
import com.yunshu.zhixue.module.student.vo.OAuthBindVO;
import com.yunshu.zhixue.module.student.vo.StudentAuthVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * C01 第三方 OAuth 登录框架。
 *
 * <p>当前本地开发使用 mock 授权：authorize 生成 state 后直接回调本地 callback，
 * 用固定 mock 账号完成登录/绑定闭环。生产环境可在此服务中替换为真实 provider 的
 * 授权码交换与用户信息查询。</p>
 */
@Service
@RequiredArgsConstructor
public class StudentOAuthService {

    private static final Set<String> PROVIDERS = Set.of("wechat", "qq", "github");
    private static final String STATE_PREFIX = "ys:oauth:state:";
    private static final String BIND_PREFIX = "ys:oauth:bind:";
    private static final long STATE_TTL_SECONDS = 300;
    private static final long BIND_TTL_SECONDS = 600;
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,32}$");

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final StudentOAuthAccountMapper oauthMapper;
    private final StudentAccountMapper studentAccountMapper;
    private final StudentAuthService studentAuthService;
    private final SmsCodeService smsCodeService;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.oauth.mock-enabled:true}")
    private boolean mockEnabled;

    @Value("${app.student-web-base-url:http://localhost:5173}")
    private String studentWebBaseUrl;

    @Value("${app.backend-base-url:http://localhost:8080}")
    private String backendBaseUrl;

    public ResponseEntity<Void> authorize(String provider, String redirect, String mockAccount) {
        String normalizedProvider = normalizeProvider(provider);
        String target = redirect == null || redirect.isBlank() ? "/" : redirect.trim();
        if (!target.startsWith("/") || target.startsWith("//")) {
            throw new BizException(ErrorCode.FORBIDDEN, "redirect 不在允许范围内");
        }
        if (!mockEnabled) {
            throw new BizException(ErrorCode.EXTERNAL_SERVICE_ERROR, "第三方登录尚未配置真实平台凭证");
        }
        String state = UUID.randomUUID().toString().replace("-", "");
        String accountSuffix = mockAccount == null || mockAccount.isBlank()
                ? "local" : mockAccount.trim();
        if (accountSuffix.length() > 64) {
            accountSuffix = accountSuffix.substring(0, 64);
        }
        String accountId = "mock-" + normalizedProvider + "-" + accountSuffix;
        OAuthState value = new OAuthState(normalizedProvider, target, accountId,
                System.currentTimeMillis() / 1000 + STATE_TTL_SECONDS);
        save(STATE_PREFIX + state, value, STATE_TTL_SECONDS);
        String callback = backendBaseUrl + "/api/v1/public/auth/oauth/" + normalizedProvider
                + "/callback?code=mock-code&state=" + state;
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(callback)).build();
    }

    public ResponseEntity<Void> callback(String provider, String code, String state,
                                         HttpServletRequest servletRequest,
                                         HttpServletResponse servletResponse) {
        String normalizedProvider = normalizeProvider(provider);
        OAuthState stateData = load(STATE_PREFIX + state, OAuthState.class);
        redis.delete(STATE_PREFIX + state);
        if (stateData == null || !normalizedProvider.equals(stateData.provider())
                || stateData.expiresAt() < System.currentTimeMillis() / 1000) {
            return redirectFrontend("/login?oauth_error=AUTH_OAUTH_STATE_INVALID");
        }
        StudentOAuthAccount binding = oauthMapper.selectOne(new LambdaQueryWrapper<StudentOAuthAccount>()
                .eq(StudentOAuthAccount::getProvider, normalizedProvider)
                .eq(StudentOAuthAccount::getProviderAccountId, stateData.accountId())
                .last("LIMIT 1"));
        if (binding != null) {
            StudentAccount student = studentAccountMapper.selectById(binding.getStudentId());
            if (student == null || !"active".equals(student.getStatus())) {
                return redirectFrontend("/login?oauth_error=AUTH_ACCOUNT_DISABLED");
            }
            studentAuthService.loginOAuth(student, servletRequest, servletResponse);
            return redirectFrontend(stateData.redirect());
        }
        String ticket = UUID.randomUUID().toString().replace("-", "");
        OAuthBindTicket bind = new OAuthBindTicket(normalizedProvider, stateData.accountId(), null,
                System.currentTimeMillis() / 1000 + BIND_TTL_SECONDS);
        save(BIND_PREFIX + ticket, bind, BIND_TTL_SECONDS);
        String target = UriComponentsBuilder.fromPath("/oauth/bind")
                .queryParam("ticket", ticket)
                .queryParam("provider", normalizedProvider)
                .build().encode().toUriString();
        return redirectFrontend(target);
    }

    @Transactional
    public OAuthBindVO bindPhone(OAuthBindPhoneRequest request, HttpServletRequest servletRequest,
                                 HttpServletResponse servletResponse) {
        OAuthBindTicket bind = load(BIND_PREFIX + request.getBindTicket(), OAuthBindTicket.class);
        if (bind == null || bind.expiresAt() < System.currentTimeMillis() / 1000) {
            throw new BizException(ErrorCode.AUTH_OAUTH_STATE_INVALID);
        }
        String phone = request.getPhone().trim();
        smsCodeService.verify(phone, "bind_phone", request.getSmsCode());
        StudentOAuthAccount existingBinding = oauthMapper.selectOne(
                new LambdaQueryWrapper<StudentOAuthAccount>()
                        .eq(StudentOAuthAccount::getProvider, bind.provider())
                        .eq(StudentOAuthAccount::getProviderAccountId, bind.accountId())
                        .last("LIMIT 1"));
        if (existingBinding != null) {
            throw new BizException(ErrorCode.AUTH_OAUTH_ACCOUNT_CONFLICT);
        }

        StudentAccount student = studentAccountMapper.selectOne(new LambdaQueryWrapper<StudentAccount>()
                .eq(StudentAccount::getPhone, phone));
        String accountAction;
        if (student == null) {
            if (!Boolean.TRUE.equals(request.getTermsAgreed())) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "请先同意用户协议与隐私政策");
            }
            if (!Boolean.TRUE.equals(request.getAgeConfirmed())) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "请确认已满 18 岁");
            }
            if (request.getPassword() == null || !PASSWORD_PATTERN.matcher(request.getPassword()).matches()) {
                throw new BizException(ErrorCode.VALIDATION_ERROR,
                        "新账号密码需为 8—32 位，且至少包含字母和数字");
            }
            student = createStudent(phone, request);
            accountAction = "created";
        } else {
            if (!"active".equals(student.getStatus())) {
                if ("cancelling".equals(student.getStatus())) {
                    throw new BizException(ErrorCode.AUTH_ACCOUNT_CANCELLING);
                }
                throw new BizException(ErrorCode.AUTH_ACCOUNT_DISABLED);
            }
            Long alreadyBound = oauthMapper.selectCount(new LambdaQueryWrapper<StudentOAuthAccount>()
                    .eq(StudentOAuthAccount::getStudentId, student.getId())
                    .eq(StudentOAuthAccount::getProvider, bind.provider()));
            if (alreadyBound != null && alreadyBound > 0) {
                throw new BizException(ErrorCode.AUTH_OAUTH_ACCOUNT_CONFLICT);
            }
            accountAction = "bound_existing";
        }

        StudentOAuthAccount oauth = new StudentOAuthAccount();
        oauth.setStudentId(student.getId());
        oauth.setProvider(bind.provider());
        oauth.setProviderAccountId(bind.accountId());
        oauth.setProviderUnionId(bind.unionId());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        oauth.setCreatedAt(now);
        oauth.setUpdatedAt(now);
        oauthMapper.insert(oauth);
        redis.delete(BIND_PREFIX + request.getBindTicket());

        StudentAuthVO auth = studentAuthService.loginOAuth(student, servletRequest, servletResponse);
        return new OAuthBindVO(auth.student(), auth.sessionExpiresAt(), auth.csrfToken(), accountAction);
    }

    private StudentAccount createStudent(String phone, OAuthBindPhoneRequest request) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        StudentAccount student = new StudentAccount();
        student.setPhone(phone);
        student.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        student.setNickname(request.getNickname() == null || request.getNickname().isBlank()
                ? "学员" + phone.substring(phone.length() - 4) : request.getNickname().trim());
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
        return student;
    }

    private String normalizeProvider(String provider) {
        String normalized = provider == null ? "" : provider.trim().toLowerCase();
        if (!PROVIDERS.contains(normalized)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的第三方登录平台");
        }
        return normalized;
    }

    private ResponseEntity<Void> redirectFrontend(String path) {
        String target = path.startsWith("/") ? path : "/";
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(studentWebBaseUrl + target)).build();
    }

    private void save(String key, Object value, long ttlSeconds) {
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value),
                    java.time.Duration.ofSeconds(ttlSeconds));
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "第三方登录状态保存失败");
        }
    }

    private <T> T load(String key, Class<T> type) {
        String json = redis.opsForValue().get(key);
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            return null;
        }
    }

    private record OAuthState(String provider, String redirect, String accountId, long expiresAt) {
    }

    private record OAuthBindTicket(String provider, String accountId, String unionId, long expiresAt) {
    }
}
