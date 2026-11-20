package com.yunshu.zhixue.module.admin.vo;

/**
 * 后台账号展示信息。ID 一律以字符串返回，避免 JS 精度丢失。
 */
public record AdminInfoVO(
        String id,
        String username,
        String displayName,
        String roleId,
        String roleCode,
        String roleName
) {
}
