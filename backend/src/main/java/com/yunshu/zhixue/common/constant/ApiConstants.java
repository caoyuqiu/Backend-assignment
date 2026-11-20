package com.yunshu.zhixue.common.constant;

/**
 * 全局常量：Cookie 名、请求头名、基础路径等，与《04.API接口设计.md》3.3 节保持一致。
 */
public final class ApiConstants {

    private ApiConstants() {
    }

    /** 接口基础路径 */
    public static final String BASE_PATH = "/api/v1";

    /** 学员端会话 Cookie */
    public static final String STUDENT_SESSION_COOKIE = "ys_student_session";
    /** 学员端 CSRF Cookie */
    public static final String STUDENT_CSRF_COOKIE = "ys_student_csrf";
    /** 管理端会话 Cookie */
    public static final String ADMIN_SESSION_COOKIE = "ys_admin_session";
    /** 管理端 CSRF Cookie */
    public static final String ADMIN_CSRF_COOKIE = "ys_admin_csrf";

    /** CSRF 请求头 */
    public static final String CSRF_HEADER = "X-CSRF-Token";
    /** 请求追踪 ID 响应头 */
    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    /** 学员端会话有效期：7 天滑动过期，绝对上限 30 天（秒） */
    public static final long STUDENT_SESSION_TTL_SECONDS = 7 * 24 * 3600L;
    public static final long STUDENT_SESSION_ABSOLUTE_TTL_SECONDS = 30 * 24 * 3600L;

    /** 管理端会话有效期：8 小时绝对过期 */
    public static final long ADMIN_SESSION_TTL_SECONDS = 8 * 3600L;
}
