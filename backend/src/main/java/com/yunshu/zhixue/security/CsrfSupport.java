package com.yunshu.zhixue.security;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * CSRF 双提交令牌工具。会话 Cookie（HttpOnly）+ 可读 CSRF Cookie，请求头需与 Cookie 一致。
 */
public final class CsrfSupport {

    private static final SecureRandom RANDOM = new SecureRandom();

    private CsrfSupport() {
    }

    /** 生成一个新的不透明随机令牌（URL 安全）。 */
    public static String issueToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** 校验请求头 {@code X-CSRF-Token} 是否与 CSRF Cookie 值一致。 */
    public static boolean matches(String cookieValue, String headerValue) {
        if (cookieValue == null || headerValue == null) {
            return false;
        }
        return MessageDigest.isEqual(cookieValue.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                headerValue.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
