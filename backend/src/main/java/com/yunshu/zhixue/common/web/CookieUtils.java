package com.yunshu.zhixue.common.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Cookie 读写：通过 Set-Cookie 头写入，支持 SameSite 与 HttpOnly/Secure 配置。
 */
@Component
public class CookieUtils {

    @Value("${app.cookie.secure:false}")
    private boolean secure;

    /** 写入 Cookie（HttpOnly 由调用方按端区分：会话 Cookie 为 HttpOnly，CSRF Cookie 可读）。 */
    public void set(HttpServletResponse response, String name, String value, boolean httpOnly, Duration maxAge) {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append('=').append(value)
                .append("; Path=/; Max-Age=").append(maxAge.toSeconds())
                .append("; SameSite=Lax");
        if (httpOnly) {
            sb.append("; HttpOnly");
        }
        if (secure) {
            sb.append("; Secure");
        }
        response.addHeader("Set-Cookie", sb.toString());
    }

    /** 清除 Cookie。 */
    public void clear(HttpServletResponse response, String name, boolean httpOnly) {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append("=; Path=/; Max-Age=0; SameSite=Lax");
        if (httpOnly) {
            sb.append("; HttpOnly");
        }
        if (secure) {
            sb.append("; Secure");
        }
        response.addHeader("Set-Cookie", sb.toString());
    }

    public static String get(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
