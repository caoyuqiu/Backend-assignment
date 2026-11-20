package com.yunshu.zhixue.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注管理端接口所需的权限点。由 {@link AuthInterceptor} 在进入业务逻辑前校验。
 * 超级管理员固定拥有全部权限，由会话数据中的权限集合天然覆盖。
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePermission {

    PermissionCode value();
}
