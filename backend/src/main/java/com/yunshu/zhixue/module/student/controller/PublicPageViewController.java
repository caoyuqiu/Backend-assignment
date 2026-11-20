package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.student.dto.PageViewRequest;
import com.yunshu.zhixue.module.student.service.PageViewService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 学员端页面访问上报（公开）。
 */
@RestController
@RequestMapping("/api/v1/public/page-views")
@RequiredArgsConstructor
public class PublicPageViewController {

    private final PageViewService pageViewService;

    @PostMapping
    public ApiResult<Map<String, Object>> record(@Valid @RequestBody PageViewRequest request,
                                                 HttpServletRequest servletRequest) {
        return ApiResult.ok(pageViewService.record(request, servletRequest));
    }
}
