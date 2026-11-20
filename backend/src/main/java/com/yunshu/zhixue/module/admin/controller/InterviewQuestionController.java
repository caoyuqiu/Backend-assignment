package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.admin.dto.InterviewQuestionOfflineRequest;
import com.yunshu.zhixue.module.admin.dto.InterviewQuestionRequest;
import com.yunshu.zhixue.module.admin.dto.InterviewQuestionReviewRequest;
import com.yunshu.zhixue.module.admin.service.InterviewQuestionService;
import com.yunshu.zhixue.module.admin.vo.InterviewQuestionImportResult;
import com.yunshu.zhixue.module.admin.vo.InterviewQuestionVO;
import com.yunshu.zhixue.security.PermissionCode;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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

/**
 * 面试题库管理接口（A06）。
 */
@RestController
@RequestMapping("/api/v1/admin/interview-questions")
@RequiredArgsConstructor
public class InterviewQuestionController {

    private final InterviewQuestionService interviewQuestionService;

    @GetMapping
    @RequirePermission(PermissionCode.INTERVIEW_QUESTION_VIEW)
    public ApiResult<PageResult<InterviewQuestionVO>> list(
            @RequestParam(required = false) String status,
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(required = false) String difficulty,
            @RequestParam(name = "dimension_id", required = false) Long dimensionId,
            @RequestParam(required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(interviewQuestionService.list(status, subjectId, difficulty,
                dimensionId, keyword, page, pageSize));
    }

    @GetMapping("/import-template")
    @RequirePermission(PermissionCode.INTERVIEW_QUESTION_EDIT)
    public void template(HttpServletResponse response) {
        interviewQuestionService.writeTemplate(response);
    }

    @PostMapping("/import")
    @RequirePermission(PermissionCode.INTERVIEW_QUESTION_EDIT)
    public ApiResult<InterviewQuestionImportResult> importQuestions(@RequestParam("file") MultipartFile file,
                                                                    HttpServletRequest servletRequest) {
        return ApiResult.ok(interviewQuestionService.importQuestions(file, servletRequest));
    }

    @GetMapping("/{interviewQuestionId}")
    @RequirePermission(PermissionCode.INTERVIEW_QUESTION_VIEW)
    public ApiResult<InterviewQuestionVO> detail(@PathVariable Long interviewQuestionId) {
        return ApiResult.ok(interviewQuestionService.detail(interviewQuestionId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(PermissionCode.INTERVIEW_QUESTION_EDIT)
    public ApiResult<InterviewQuestionVO> create(@Valid @RequestBody InterviewQuestionRequest request,
                                                 HttpServletRequest servletRequest) {
        return ApiResult.ok(interviewQuestionService.create(request, servletRequest));
    }

    @PutMapping("/{interviewQuestionId}")
    @RequirePermission(PermissionCode.INTERVIEW_QUESTION_EDIT)
    public ApiResult<InterviewQuestionVO> update(@PathVariable Long interviewQuestionId,
                                                 @Valid @RequestBody InterviewQuestionRequest request,
                                                 HttpServletRequest servletRequest) {
        return ApiResult.ok(interviewQuestionService.update(interviewQuestionId, request, servletRequest));
    }

    @PostMapping("/{interviewQuestionId}/review")
    @RequirePermission(PermissionCode.INTERVIEW_QUESTION_REVIEW)
    public ApiResult<InterviewQuestionVO> review(@PathVariable Long interviewQuestionId,
                                                 @Valid @RequestBody InterviewQuestionReviewRequest request,
                                                 HttpServletRequest servletRequest) {
        return ApiResult.ok(interviewQuestionService.review(interviewQuestionId, request, servletRequest));
    }

    @PostMapping("/{interviewQuestionId}/offline")
    @RequirePermission(PermissionCode.INTERVIEW_QUESTION_REVIEW)
    public ApiResult<InterviewQuestionVO> offline(@PathVariable Long interviewQuestionId,
                                                  @RequestBody(required = false) InterviewQuestionOfflineRequest request,
                                                  HttpServletRequest servletRequest) {
        return ApiResult.ok(interviewQuestionService.offline(interviewQuestionId, request, servletRequest));
    }

    @PostMapping("/{interviewQuestionId}/resubmit")
    @RequirePermission(PermissionCode.INTERVIEW_QUESTION_EDIT)
    public ApiResult<InterviewQuestionVO> resubmit(@PathVariable Long interviewQuestionId,
                                                   HttpServletRequest servletRequest) {
        return ApiResult.ok(interviewQuestionService.resubmit(interviewQuestionId, servletRequest));
    }
}
