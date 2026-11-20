package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.admin.dto.CourseRequest;
import com.yunshu.zhixue.module.admin.service.CourseService;
import com.yunshu.zhixue.module.admin.vo.CourseAdminVO;
import com.yunshu.zhixue.module.admin.vo.CourseImportResult;
import com.yunshu.zhixue.security.PermissionCode;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 课程库管理接口（A04）。
 */
@RestController
@RequestMapping("/api/v1/admin/courses")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;

    @GetMapping
    @RequirePermission(PermissionCode.COURSE_MANAGE)
    public ApiResult<PageResult<CourseAdminVO>> list(
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(courseService.list(subjectId, keyword, page, pageSize));
    }

    @GetMapping("/import-template")
    @RequirePermission(PermissionCode.COURSE_IMPORT)
    public void template(HttpServletResponse response) {
        courseService.writeTemplate(response);
    }

    @PostMapping("/import")
    @RequirePermission(PermissionCode.COURSE_IMPORT)
    public ApiResult<CourseImportResult> importCourses(@RequestParam("file") MultipartFile file,
                                                       HttpServletRequest servletRequest) {
        return ApiResult.ok(courseService.importCourses(file, servletRequest));
    }

    @GetMapping("/{courseId}")
    @RequirePermission(PermissionCode.COURSE_MANAGE)
    public ApiResult<CourseAdminVO> detail(@PathVariable Long courseId) {
        return ApiResult.ok(courseService.detail(courseId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(PermissionCode.COURSE_MANAGE)
    public ApiResult<CourseAdminVO> create(@Valid @RequestBody CourseRequest request,
                                           HttpServletRequest servletRequest) {
        return ApiResult.ok(courseService.create(request, servletRequest));
    }

    @PutMapping("/{courseId}")
    @RequirePermission(PermissionCode.COURSE_MANAGE)
    public ApiResult<CourseAdminVO> update(@PathVariable Long courseId,
                                           @Valid @RequestBody CourseRequest request,
                                           HttpServletRequest servletRequest) {
        return ApiResult.ok(courseService.update(courseId, request, servletRequest));
    }

    @DeleteMapping("/{courseId}")
    @RequirePermission(PermissionCode.COURSE_MANAGE)
    public ApiResult<Map<String, Object>> delete(@PathVariable Long courseId,
                                                 HttpServletRequest servletRequest) {
        return ApiResult.ok(courseService.delete(courseId, servletRequest));
    }
}
