package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.student.dto.AppealCreateRequest;
import com.yunshu.zhixue.module.student.service.StudentAppealService;
import com.yunshu.zhixue.module.student.vo.AppealDetailVO;
import com.yunshu.zhixue.module.student.vo.AppealEligibilityVO;
import com.yunshu.zhixue.module.student.vo.AppealVO;
import com.yunshu.zhixue.security.AuthContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员端简答申诉（C12）。
 */
@RestController
@RequestMapping("/api/v1/student/appeals")
@RequiredArgsConstructor
public class StudentAppealController {

    private final StudentAppealService appealService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<AppealVO> create(@Valid @RequestBody AppealCreateRequest request) {
        return ApiResult.ok(appealService.create(AuthContext.currentId(), request));
    }

    @GetMapping
    public ApiResult<PageResult<AppealVO>> list(
            @RequestParam(required = false) String status,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "10") long pageSize) {
        return ApiResult.ok(appealService.list(AuthContext.currentId(), status, page, pageSize));
    }

    @GetMapping("/eligibility")
    public ApiResult<AppealEligibilityVO> eligibility(
            @RequestParam(name = "short_answer_grading_id") Long gradingId) {
        return ApiResult.ok(appealService.eligibility(AuthContext.currentId(), gradingId));
    }

    @GetMapping("/{appealId}")
    public ApiResult<AppealDetailVO> detail(@PathVariable Long appealId) {
        return ApiResult.ok(appealService.detail(AuthContext.currentId(), appealId));
    }
}
