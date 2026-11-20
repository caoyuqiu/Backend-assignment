package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.admin.dto.ExportApprovalRequest;
import com.yunshu.zhixue.module.admin.dto.StudentExportRequest;
import com.yunshu.zhixue.module.admin.dto.StudentPlaintextExportRequest;
import com.yunshu.zhixue.module.admin.dto.StudentStatusRequest;
import com.yunshu.zhixue.module.admin.service.StudentAdminService;
import com.yunshu.zhixue.module.admin.service.StudentExportService;
import com.yunshu.zhixue.module.admin.vo.ExportRequestVO;
import com.yunshu.zhixue.module.admin.vo.FootprintBriefVO;
import com.yunshu.zhixue.module.admin.vo.InterviewSessionBriefVO;
import com.yunshu.zhixue.module.admin.vo.PracticeSessionBriefVO;
import com.yunshu.zhixue.module.admin.vo.PracticedQuestionBriefVO;
import com.yunshu.zhixue.module.admin.vo.StudentAdminSummaryVO;
import com.yunshu.zhixue.module.admin.vo.StudentDetailVO;
import com.yunshu.zhixue.security.PermissionCode;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/**
 * 学员管理接口（A11）。
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class StudentAdminController {

    private final StudentAdminService studentAdminService;
    private final StudentExportService studentExportService;

    @GetMapping("/students")
    @RequirePermission(PermissionCode.STUDENT_VIEW)
    public ApiResult<PageResult<StudentAdminSummaryVO>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(studentAdminService.list(keyword, status, page, pageSize));
    }

    @GetMapping("/students/{studentId}")
    @RequirePermission(PermissionCode.STUDENT_VIEW)
    public ApiResult<StudentDetailVO> detail(@PathVariable Long studentId) {
        return ApiResult.ok(studentAdminService.detail(studentId));
    }

    @GetMapping("/students/{studentId}/learning-footprints")
    @RequirePermission(PermissionCode.STUDENT_VIEW)
    public ApiResult<PageResult<FootprintBriefVO>> footprints(
            @PathVariable Long studentId,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(studentAdminService.listFootprints(studentId, page, pageSize));
    }

    @GetMapping("/students/{studentId}/practice-sessions")
    @RequirePermission(PermissionCode.STUDENT_VIEW)
    public ApiResult<PageResult<PracticeSessionBriefVO>> practiceSessions(
            @PathVariable Long studentId,
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(name = "date_from", required = false) String dateFrom,
            @RequestParam(name = "date_to", required = false) String dateTo,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(studentAdminService.listPracticeSessions(studentId, subjectId,
                dateFrom, dateTo, page, pageSize));
    }

    @GetMapping("/students/{studentId}/practiced-questions")
    @RequirePermission(PermissionCode.STUDENT_VIEW)
    public ApiResult<PageResult<PracticedQuestionBriefVO>> practicedQuestions(
            @PathVariable Long studentId,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(studentAdminService.listPracticedQuestions(studentId, page, pageSize));
    }

    @GetMapping("/students/{studentId}/interview-sessions")
    @RequirePermission(PermissionCode.STUDENT_VIEW)
    public ApiResult<PageResult<InterviewSessionBriefVO>> interviewSessions(
            @PathVariable Long studentId,
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(required = false) String status,
            @RequestParam(name = "date_from", required = false) String dateFrom,
            @RequestParam(name = "date_to", required = false) String dateTo,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(studentAdminService.listInterviewSessions(studentId, subjectId, status,
                dateFrom, dateTo, page, pageSize));
    }

    @PatchMapping("/students/{studentId}/status")
    @RequirePermission(PermissionCode.STUDENT_STATUS)
    public ApiResult<StudentAdminSummaryVO> updateStatus(@PathVariable Long studentId,
                                                         @Valid @RequestBody StudentStatusRequest request,
                                                         HttpServletRequest servletRequest) {
        return ApiResult.ok(studentAdminService.updateStatus(studentId, request, servletRequest));
    }

    @PostMapping("/student-exports/masked")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(PermissionCode.STUDENT_EXPORT_MASKED)
    public ApiResult<ExportRequestVO> exportMasked(
            @RequestBody(required = false) StudentExportRequest request,
            HttpServletRequest servletRequest) {
        return ApiResult.ok(studentExportService.createMasked(request, servletRequest));
    }

    @PostMapping("/student-exports/plaintext")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(PermissionCode.STUDENT_EXPORT_PLAINTEXT_APPLY)
    public ApiResult<ExportRequestVO> applyPlaintext(
            @Valid @RequestBody StudentPlaintextExportRequest request,
            HttpServletRequest servletRequest) {
        return ApiResult.ok(studentExportService.applyPlaintext(request, servletRequest));
    }

    @GetMapping("/student-exports")
    @RequirePermission(PermissionCode.STUDENT_EXPORT_MASKED)
    public ApiResult<PageResult<ExportRequestVO>> listExports(
            @RequestParam(name = "export_type", required = false) String exportType,
            @RequestParam(required = false) String status,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(studentExportService.list(exportType, status, page, pageSize));
    }

    @GetMapping("/student-exports/{exportId}")
    @RequirePermission(PermissionCode.STUDENT_EXPORT_MASKED)
    public ApiResult<ExportRequestVO> exportDetail(@PathVariable Long exportId) {
        return ApiResult.ok(studentExportService.detail(exportId));
    }

    @PostMapping("/student-exports/{exportId}/approve")
    @RequirePermission(PermissionCode.STUDENT_EXPORT_PLAINTEXT_APPROVE)
    public ApiResult<ExportRequestVO> approveExport(@PathVariable Long exportId,
                                                    @Valid @RequestBody ExportApprovalRequest request,
                                                    HttpServletRequest servletRequest) {
        return ApiResult.ok(studentExportService.approve(exportId, request, servletRequest));
    }

    @GetMapping("/student-exports/{exportId}/download")
    public void downloadExport(@PathVariable Long exportId,
                               HttpServletResponse response,
                               HttpServletRequest servletRequest) throws IOException {
        studentExportService.download(exportId, response, servletRequest);
    }
}
