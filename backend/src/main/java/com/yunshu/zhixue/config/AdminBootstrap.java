package com.yunshu.zhixue.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yunshu.zhixue.module.admin.entity.AdminUser;
import com.yunshu.zhixue.module.admin.entity.Role;
import com.yunshu.zhixue.module.admin.mapper.AdminUserMapper;
import com.yunshu.zhixue.module.admin.mapper.RoleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 初始化默认后台账号：仅在 admin_users 为空时创建，便于本地开发登录。
 * 生产环境请通过环境变量覆盖默认账号密码，或部署后立即修改密码。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin.username:admin}")
    private String username;

    @Value("${app.bootstrap.admin.password:Admin@123456}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        Long count = adminUserMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }
        Role role = roleMapper.selectOne(new LambdaQueryWrapper<Role>().eq(Role::getCode, "super_admin"));
        if (role == null) {
            log.warn("未找到 super_admin 角色，跳过默认后台账号初始化");
            return;
        }
        AdminUser admin = new AdminUser();
        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setDisplayName("超级管理员");
        admin.setRoleId(role.getId());
        admin.setStatus("active");
        admin.setFailedLoginAttempts(0);
        try {
            adminUserMapper.insert(admin);
            log.warn("已创建默认后台账号 [{}]，初始密码来自 app.bootstrap.admin.password（默认 Admin@123456），请尽快修改", username);
        } catch (Exception e) {
            log.warn("默认后台账号创建失败（可能已存在）：{}", e.getMessage());
        }
    }
}
