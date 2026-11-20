package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdminUserUpdateRequest {

    @NotBlank(message = "请输入显示名")
    @Size(max = 50, message = "显示名最长 50 位")
    private String displayName;

    @NotNull(message = "请选择角色")
    private Long roleId;
}
