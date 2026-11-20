package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.student.dto.PracticeGradeRequest;
import com.yunshu.zhixue.module.student.dto.PracticeStartRequest;
import com.yunshu.zhixue.module.student.dto.PracticeSubmissionRequest;
import com.yunshu.zhixue.module.student.service.StudentPracticeService;
import com.yunshu.zhixue.module.student.vo.PracticeGradeVO;
import com.yunshu.zhixue.module.student.vo.PracticeQuotaVO;
import com.yunshu.zhixue.module.student.vo.PracticeSessionDetailVO;
import com.yunshu.zhixue.module.student.vo.PracticeSessionSummaryVO;
import com.yunshu.zhixue.module.student.vo.PracticeStartVO;
import com.yunshu.zhixue.module.student.vo.PracticeSubmissionVO;
import com.yunshu.zhixue.security.AuthContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 学员端刷题接口（C05）：开始、判分、交卷、历史、结果与阶段进度重置。
 */
@RestController
@RequestMapping("/api/v1/student/practice")
@RequiredArgsConstructor
public class StudentPracticeController {

    private final StudentPracticeService practiceService;

    @GetMapping("/quota")
    public ApiResult<PracticeQuotaVO> quota() {
        return ApiResult.ok(practiceService.quota(AuthContext.currentId()));
    }

    @PostMapping("/sessions")
    public ApiResult<PracticeStartVO> start(@Valid @RequestBody PracticeStartRequest request) {
        return ApiResult.ok(practiceService.start(AuthContext.currentId(), request));
    }

    @PostMapping("/answers/grade")
    public ApiResult<PracticeGradeVO> grade(@Valid @RequestBody PracticeGradeRequest request) {
        return ApiResult.ok(practiceService.grade(AuthContext.currentId(), request));
    }

    @PostMapping("/submissions")
    public ResponseEntity<ApiResult<PracticeSubmissionVO>> submit(
            @Valid @RequestBody PracticeSubmissionRequest request) {
        PracticeSubmissionVO result = practiceService.submit(AuthContext.currentId(), request);
        return ResponseEntity
                .status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(ApiResult.ok(result));
    }

    @GetMapping("/sessions")
    public ApiResult<PageResult<PracticeSessionSummaryVO>> history(
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(name = "stage_id", required = false) Long stageId,
            @RequestParam(name = "date_from", required = false) String dateFrom,
            @RequestParam(name = "date_to", required = false) String dateTo,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "10") long pageSize) {
        return ApiResult.ok(practiceService.history(AuthContext.currentId(), subjectId, stageId,
                dateFrom, dateTo, page, pageSize));
    }

    @GetMapping("/sessions/{sessionId}")
    public ApiResult<PracticeSessionDetailVO> detail(@PathVariable Long sessionId) {
        return ApiResult.ok(practiceService.detail(AuthContext.currentId(), sessionId));
    }

    @DeleteMapping("/stages/{stageId}/records")
    public ApiResult<Map<String, Object>> resetStage(@PathVariable Long stageId) {
        return ApiResult.ok(practiceService.resetStage(AuthContext.currentId(), stageId));
    }
}
