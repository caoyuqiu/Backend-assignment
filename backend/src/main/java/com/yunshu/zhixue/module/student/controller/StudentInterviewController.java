package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.student.dto.InterviewAnswerRequest;
import com.yunshu.zhixue.module.student.dto.InterviewStartRequest;
import com.yunshu.zhixue.module.student.service.InterviewService;
import com.yunshu.zhixue.module.student.vo.InterviewAnswerVO;
import com.yunshu.zhixue.module.student.vo.InterviewConfigVO;
import com.yunshu.zhixue.module.student.vo.InterviewFinishVO;
import com.yunshu.zhixue.module.student.vo.InterviewReportSummaryVO;
import com.yunshu.zhixue.module.student.vo.InterviewReportVO;
import com.yunshu.zhixue.module.student.vo.InterviewSessionDetailVO;
import com.yunshu.zhixue.module.student.vo.InterviewSessionSummaryVO;
import com.yunshu.zhixue.module.student.vo.InterviewStartVO;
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
 * 学员端 AI 面试（C07）。
 */
@RestController
@RequestMapping("/api/v1/student/interview")
@RequiredArgsConstructor
public class StudentInterviewController {

    private final InterviewService interviewService;

    @GetMapping("/config")
    public ApiResult<InterviewConfigVO> config() {
        return ApiResult.ok(interviewService.config(AuthContext.currentId()));
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<InterviewStartVO> start(@Valid @RequestBody InterviewStartRequest request) {
        return ApiResult.ok(interviewService.start(AuthContext.currentId(), request));
    }

    @GetMapping("/sessions")
    public ApiResult<PageResult<InterviewSessionSummaryVO>> history(
            @RequestParam(required = false) String status,
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(name = "date_from", required = false) String dateFrom,
            @RequestParam(name = "date_to", required = false) String dateTo,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "10") long pageSize) {
        return ApiResult.ok(interviewService.history(AuthContext.currentId(), status, subjectId,
                dateFrom, dateTo, page, pageSize));
    }

    @GetMapping("/sessions/{sessionId}")
    public ApiResult<InterviewSessionDetailVO> session(@PathVariable Long sessionId) {
        return ApiResult.ok(interviewService.sessionDetail(AuthContext.currentId(), sessionId));
    }

    @PostMapping("/sessions/{sessionId}/answers")
    public ApiResult<InterviewAnswerVO> answer(@PathVariable Long sessionId,
                                               @Valid @RequestBody InterviewAnswerRequest request) {
        return ApiResult.ok(interviewService.answer(AuthContext.currentId(), sessionId, request));
    }

    @PostMapping("/sessions/{sessionId}/finish")
    public ApiResult<InterviewFinishVO> finish(@PathVariable Long sessionId) {
        return ApiResult.ok(interviewService.finish(AuthContext.currentId(), sessionId));
    }

    @GetMapping("/reports")
    public ApiResult<PageResult<InterviewReportSummaryVO>> reports(
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(required = false) String difficulty,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "10") long pageSize) {
        return ApiResult.ok(interviewService.reports(AuthContext.currentId(), subjectId,
                difficulty, page, pageSize));
    }

    @GetMapping("/reports/{reportId}")
    public ApiResult<InterviewReportVO> report(@PathVariable Long reportId) {
        return ApiResult.ok(interviewService.report(AuthContext.currentId(), reportId));
    }
}
