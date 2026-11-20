package com.yunshu.zhixue.module.admin.vo;

public record PermissionVO(
        String id,
        String code,
        String name,
        String description,
        Integer sortOrder
) {
}
