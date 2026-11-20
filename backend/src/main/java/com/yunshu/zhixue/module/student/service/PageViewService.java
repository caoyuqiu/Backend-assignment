package com.yunshu.zhixue.module.student.service;

import com.yunshu.zhixue.common.constant.ApiConstants;
import com.yunshu.zhixue.module.student.dto.PageViewRequest;
import com.yunshu.zhixue.module.student.entity.StudentPageView;
import com.yunshu.zhixue.module.student.mapper.StudentPageViewMapper;
import com.yunshu.zhixue.security.SessionData;
import com.yunshu.zhixue.security.SessionManager;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Map;

/**
 * 学员端页面 PV 上报。
 */
@Service
@RequiredArgsConstructor
public class PageViewService {

    private final StudentPageViewMapper pageViewMapper;
    private final SessionManager sessionManager;

    public Map<String, Object> record(PageViewRequest request, HttpServletRequest servletRequest) {
        StudentPageView view = new StudentPageView();
        String token = cookie(servletRequest, ApiConstants.STUDENT_SESSION_COOKIE);
        SessionData session = sessionManager.get(SessionData.TYPE_STUDENT, token);
        if (session != null) {
            view.setStudentId(session.id());
        } else {
            view.setVisitorKey(trim(request.getVisitorKey(), 64));
        }
        view.setPagePath(trim(request.getPagePath(), 255));
        view.setPageTitle(trim(request.getPageTitle(), 100));
        view.setReferrer(trim(request.getReferrer(), 500));
        view.setIp(trim(clientIp(servletRequest), 45));
        view.setUserAgent(trim(servletRequest.getHeader("User-Agent"), 512));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        view.setViewedAt(now);
        view.setCreatedAt(now);
        pageViewMapper.insert(view);
        return Map.of("recorded", true);
    }

    private static String cookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        return Arrays.stream(cookies)
                .filter(cookie -> name.equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static String trim(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String result = value.trim();
        return result.length() > maxLength ? result.substring(0, maxLength) : result;
    }
}
