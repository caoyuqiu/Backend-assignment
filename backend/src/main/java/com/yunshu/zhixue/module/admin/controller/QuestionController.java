package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.admin.dto.QuestionOfflineRequest;
import com.yunshu.zhixue.module.admin.dto.QuestionRequest;
import com.yunshu.zhixue.module.admin.dto.QuestionReviewRequest;
import com.yunshu.zhixue.module.admin.service.QuestionService;
import com.yunshu.zhixue.module.admin.vo.QuestionDetailVO;
import com.yunshu.zhixue.module.admin.vo.QuestionImportResult;
import com.yunshu.zhixue.module.admin.vo.QuestionSummaryVO;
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
 * 刷题题库管理接口（A05）。
 */
@RestController
@RequestMapping("/api/v1/admin/questions")
@RequiredArgsConstructor
public class QuestionController {

    private final QuestionService questionService;

    @GetMapping
    @RequirePermission(PermissionCode.QUESTION_VIEW)
    public ApiResult<PageResult<QuestionSummaryVO>> list(
            @RequestParam(required = false) String status,
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(name = "stage_id", required = false) Long stageId,
            @RequestParam(name = "dimension_id", required = false) Long dimensionId,
            @RequestParam(name = "question_type", required = false) String questionType,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(questionService.list(status, subjectId, stageId, dimensionId,
                questionType, difficulty, keyword, page, pageSize));
    }

    @GetMapping("/import-template")
    @RequirePermission(PermissionCode.QUESTION_EDIT)
    public void template(HttpServletResponse response) {
        questionService.writeTemplate(response);
    }

    @PostMapping("/import")
    @RequirePermission(PermissionCode.QUESTION_EDIT)
    public ApiResult<QuestionImportResult> importQuestions(@RequestParam("file") MultipartFile file,
                                                           HttpServletRequest servletRequest) {
        return ApiResult.ok(questionService.importQuestions(file, servletRequest));
    }

    @GetMapping("/{questionId}")
    @RequirePermission(PermissionCode.QUESTION_VIEW)
    public ApiResult<QuestionDetailVO> detail(@PathVariable Long questionId) {
        return ApiResult.ok(questionService.detail(questionId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(PermissionCode.QUESTION_EDIT)
    public ApiResult<QuestionDetailVO> create(@Valid @RequestBody QuestionRequest request,
                                              HttpServletRequest servletRequest) {
        return ApiResult.ok(questionService.create(request, servletRequest));
    }

    @PutMapping("/{questionId}")
    @RequirePermission(PermissionCode.QUESTION_EDIT)
    public ApiResult<QuestionDetailVO> update(@PathVariable Long questionId,
                                              @Valid @RequestBody QuestionRequest request,
                                              HttpServletRequest servletRequest) {
        return ApiResult.ok(questionService.update(questionId, request, servletRequest));
    }

    @PostMapping("/{questionId}/review")
    @RequirePermission(PermissionCode.QUESTION_REVIEW)
    public ApiResult<QuestionDetailVO> review(@PathVariable Long questionId,
                                              @Valid @RequestBody QuestionReviewRequest request,
                                              HttpServletRequest servletRequest) {
        return ApiResult.ok(questionService.review(questionId, request, servletRequest));
    }

    @PostMapping("/{questionId}/offline")
    @RequirePermission(PermissionCode.QUESTION_REVIEW)
    public ApiResult<QuestionDetailVO> offline(@PathVariable Long questionId,
                                               @RequestBody(required = false) QuestionOfflineRequest request,
                                               HttpServletRequest servletRequest) {
        return ApiResult.ok(questionService.offline(questionId, request, servletRequest));
    }

    @PostMapping("/{questionId}/resubmit")
    @RequirePermission(PermissionCode.QUESTION_EDIT)
    public ApiResult<QuestionDetailVO> resubmit(@PathVariable Long questionId,
                                                HttpServletRequest servletRequest) {
        return ApiResult.ok(questionService.resubmit(questionId, servletRequest));
    }
}
