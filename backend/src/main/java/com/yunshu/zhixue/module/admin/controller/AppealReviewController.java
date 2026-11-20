package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.admin.dto.AppealReviewRequest;
import com.yunshu.zhixue.module.admin.service.AppealReviewService;
import com.yunshu.zhixue.module.admin.vo.AppealAdminSummaryVO;
import com.yunshu.zhixue.module.admin.vo.AppealDetailVO;
import com.yunshu.zhixue.module.admin.vo.AppealVO;
import com.yunshu.zhixue.security.PermissionCode;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 批改复核中心接口（A12）。
 */
@RestController
@RequestMapping("/api/v1/admin/appeals")
@RequiredArgsConstructor
public class AppealReviewController {

    private final AppealReviewService appealReviewService;

    @GetMapping
    @RequirePermission(PermissionCode.APPEAL_REVIEW)
    public ApiResult<PageResult<AppealAdminSummaryVO>> list(
            @RequestParam(required = false) String status,
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(required = false) String keyword,
            @RequestParam(name = "date_from", required = false) String dateFrom,
            @RequestParam(name = "date_to", required = false) String dateTo,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(appealReviewService.list(status, subjectId, keyword, dateFrom, dateTo,
                page, pageSize));
    }

    @GetMapping("/{appealId}")
    @RequirePermission(PermissionCode.APPEAL_REVIEW)
    public ApiResult<AppealDetailVO> detail(@PathVariable Long appealId) {
        return ApiResult.ok(appealReviewService.detail(appealId));
    }

    @PostMapping("/{appealId}/review")
    @RequirePermission(PermissionCode.APPEAL_REVIEW)
    public ApiResult<AppealVO> review(@PathVariable Long appealId,
                                      @Valid @RequestBody AppealReviewRequest request,
                                      HttpServletRequest servletRequest) {
        return ApiResult.ok(appealReviewService.review(appealId, request, servletRequest));
    }
}
