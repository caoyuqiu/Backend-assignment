package com.yunshu.zhixue.security;

import java.util.List;

/**
 * 会话中保存的最小身份信息。不把密码、完整手机号等敏感信息放入会话。
 *
 * @param id          学员 ID 或后台账号 ID
 * @param type        {@code student} / {@code admin}
 * @param roleCode    后台角色编码；学员端为 {@code null}
 * @param permissions 后台权限点编码集合；学员端为空
 */
public record SessionData(
        Long id,
        String type,
        String roleCode,
        List<String> permissions
) {
    public static final String TYPE_STUDENT = "student";
    public static final String TYPE_ADMIN = "admin";
}
