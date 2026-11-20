package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdminUserCreateRequest {

    @NotBlank(message = "请输入用户名")
    @Size(min = 4, max = 50, message = "用户名长度需为 4—50 位")
    private String username;

    @NotBlank(message = "请输入显示名")
    @Size(max = 50, message = "显示名最长 50 位")
    private String displayName;

    @NotNull(message = "请选择角色")
    private Long roleId;

    @NotBlank(message = "请输入初始密码")
    @Size(min = 8, max = 32, message = "密码长度需为 8—32 位")
    private String password;
}
