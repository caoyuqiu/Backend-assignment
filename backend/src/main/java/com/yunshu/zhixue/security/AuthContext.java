package com.yunshu.zhixue.security;

/**
 * 请求级登录身份上下文，由 {@link AuthInterceptor} 填充。
 */
public final class AuthContext {

    private static final ThreadLocal<SessionData> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_TOKEN = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(SessionData session, String token) {
        CURRENT.set(session);
        CURRENT_TOKEN.set(token);
    }

    public static String currentToken() {
        return CURRENT_TOKEN.get();
    }

    public static SessionData get() {
        return CURRENT.get();
    }

    public static Long currentId() {
        SessionData s = CURRENT.get();
        return s == null ? null : s.id();
    }

    public static boolean isStudent() {
        SessionData s = CURRENT.get();
        return s != null && SessionData.TYPE_STUDENT.equals(s.type());
    }

    public static boolean isAdmin() {
        SessionData s = CURRENT.get();
        return s != null && SessionData.TYPE_ADMIN.equals(s.type());
    }

    public static boolean hasPermission(String permissionCode) {
        SessionData s = CURRENT.get();
        return s != null && s.permissions() != null && s.permissions().contains(permissionCode);
    }

    public static void clear() {
        CURRENT.remove();
        CURRENT_TOKEN.remove();
    }
}
