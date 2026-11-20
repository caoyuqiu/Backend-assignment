package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class RolePermissionUpdateRequest {

    @NotNull(message = "permission_codes 不能为空")
    private List<String> permissionCodes;
}
