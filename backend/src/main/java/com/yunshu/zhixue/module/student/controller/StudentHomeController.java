package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.student.service.StudentHomeService;
import com.yunshu.zhixue.module.student.vo.StudentHomeVO;
import com.yunshu.zhixue.security.AuthContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员登录首页聚合（C02）。
 */
@RestController
@RequestMapping("/api/v1/student/home")
@RequiredArgsConstructor
public class StudentHomeController {

    private final StudentHomeService homeService;

    @GetMapping
    public ApiResult<StudentHomeVO> home() {
        return ApiResult.ok(homeService.home(AuthContext.currentId()));
    }
}
