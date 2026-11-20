package com.yunshu.zhixue.module.admin.vo;

import java.time.Instant;
import java.util.List;

/**
 * 后台会话信息（登录成功与获取当前会话共用）。
 */
public record AdminSessionVO(
        AdminInfoVO admin,
        List<String> permissions,
        Instant sessionExpiresAt,
        String csrfToken
) {
}
