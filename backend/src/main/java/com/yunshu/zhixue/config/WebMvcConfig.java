package com.yunshu.zhixue.config;

import com.yunshu.zhixue.common.constant.ApiConstants;
import com.yunshu.zhixue.security.AuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册认证拦截器：仅对学员端/管理端接口生效，公开接口放行。
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns(
                        ApiConstants.BASE_PATH + "/student/**",
                        ApiConstants.BASE_PATH + "/admin/**"
                )
                // 后台登录与验证码为公开接口，不要求会话与 CSRF
                .excludePathPatterns(
                        ApiConstants.BASE_PATH + "/admin/auth/login",
                        ApiConstants.BASE_PATH + "/admin/auth/captcha"
                );
    }
}
