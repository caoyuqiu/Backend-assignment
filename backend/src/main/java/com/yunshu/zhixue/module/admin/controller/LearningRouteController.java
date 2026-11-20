package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.admin.dto.LearningRouteRequest;
import com.yunshu.zhixue.module.admin.dto.RouteCoursesRequest;
import com.yunshu.zhixue.module.admin.service.LearningRouteService;
import com.yunshu.zhixue.module.admin.vo.LearningRouteVO;
import com.yunshu.zhixue.security.PermissionCode;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 学习路线管理接口（A08）。
 */
@RestController
@RequestMapping("/api/v1/admin/learning-routes")
@RequiredArgsConstructor
public class LearningRouteController {

    private final LearningRouteService learningRouteService;

    @GetMapping
    @RequirePermission(PermissionCode.LEARNING_ROUTE_MANAGE)
    public ApiResult<PageResult<LearningRouteVO>> list(
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(learningRouteService.list(subjectId, keyword, page, pageSize));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(PermissionCode.LEARNING_ROUTE_MANAGE)
    public ApiResult<LearningRouteVO> create(@Valid @RequestBody LearningRouteRequest request,
                                             HttpServletRequest servletRequest) {
        return ApiResult.ok(learningRouteService.create(request, servletRequest));
    }

    @GetMapping("/{routeId}")
    @RequirePermission(PermissionCode.LEARNING_ROUTE_MANAGE)
    public ApiResult<LearningRouteVO> detail(@PathVariable Long routeId) {
        return ApiResult.ok(learningRouteService.detail(routeId));
    }

    @PutMapping("/{routeId}")
    @RequirePermission(PermissionCode.LEARNING_ROUTE_MANAGE)
    public ApiResult<LearningRouteVO> update(@PathVariable Long routeId,
                                             @Valid @RequestBody LearningRouteRequest request,
                                             HttpServletRequest servletRequest) {
        return ApiResult.ok(learningRouteService.update(routeId, request, servletRequest));
    }

    @DeleteMapping("/{routeId}")
    @RequirePermission(PermissionCode.LEARNING_ROUTE_MANAGE)
    public ApiResult<Map<String, Object>> delete(@PathVariable Long routeId,
                                                 HttpServletRequest servletRequest) {
        return ApiResult.ok(learningRouteService.delete(routeId, servletRequest));
    }

    @PutMapping("/{routeId}/courses")
    @RequirePermission(PermissionCode.LEARNING_ROUTE_MANAGE)
    public ApiResult<LearningRouteVO> setCourses(@PathVariable Long routeId,
                                                 @Valid @RequestBody RouteCoursesRequest request,
                                                 HttpServletRequest servletRequest) {
        return ApiResult.ok(learningRouteService.setCourses(routeId, request, servletRequest));
    }
}
