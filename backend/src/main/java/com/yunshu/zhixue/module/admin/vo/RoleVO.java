package com.yunshu.zhixue.module.admin.vo;

import java.util.List;

public record RoleVO(
        String id,
        String code,
        String name,
        String description,
        Integer isSystem,
        List<PermissionVO> permissions
) {
}
