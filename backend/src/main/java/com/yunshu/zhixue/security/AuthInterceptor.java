package com.yunshu.zhixue.security;

import com.yunshu.zhixue.common.constant.ApiConstants;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.Set;

/**
 * 登录态、CSRF 与后台权限校验。
 *
 * <p>学员端/管理端使用独立 Cookie 会话；写请求强制 CSRF 双提交校验；
 * 管理端接口可标注 {@link RequirePermission} 声明所需权限点。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final SessionManager sessionManager;

    public AuthInterceptor(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        String type = resolveRealm(request);
        if (type == null) {
            return true;
        }

        String sessionCookieName = SessionData.TYPE_ADMIN.equals(type)
                ? ApiConstants.ADMIN_SESSION_COOKIE : ApiConstants.STUDENT_SESSION_COOKIE;
        String csrfCookieName = SessionData.TYPE_ADMIN.equals(type)
                ? ApiConstants.ADMIN_CSRF_COOKIE : ApiConstants.STUDENT_CSRF_COOKIE;

        String sessionToken = getCookie(request, sessionCookieName);
        SessionData session = sessionManager.get(type, sessionToken);
        if (session == null) {
            throw new BizException(sessionToken == null ? ErrorCode.UNAUTHENTICATED : ErrorCode.SESSION_EXPIRED);
        }

        // 写请求必须通过 CSRF 双提交校验
        if (WRITE_METHODS.contains(request.getMethod())) {
            String csrfCookie = getCookie(request, csrfCookieName);
            String csrfHeader = request.getHeader(ApiConstants.CSRF_HEADER);
            if (!CsrfSupport.matches(csrfCookie, csrfHeader)) {
                throw new BizException(ErrorCode.CSRF_INVALID);
            }
        }

        AuthContext.set(session, sessionToken);

        // 管理端：声明了权限点则校验
        if (SessionData.TYPE_ADMIN.equals(type)) {
            RequirePermission require = handlerMethod.getMethodAnnotation(RequirePermission.class);
            if (require != null && !AuthContext.hasPermission(require.value().getCode())) {
                throw new BizException(ErrorCode.FORBIDDEN);
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        AuthContext.clear();
    }

    private String resolveRealm(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri.startsWith(ApiConstants.BASE_PATH + "/admin")) {
            return SessionData.TYPE_ADMIN;
        }
        if (uri.startsWith(ApiConstants.BASE_PATH + "/student")) {
            return SessionData.TYPE_STUDENT;
        }
        return null;
    }

    private String getCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        return Arrays.stream(cookies)
                .filter(c -> name.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }
}
