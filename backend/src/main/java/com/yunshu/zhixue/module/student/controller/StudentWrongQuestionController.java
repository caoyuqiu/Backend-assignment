package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.student.dto.WrongQuestionBatchRequest;
import com.yunshu.zhixue.module.student.dto.WrongQuestionStatusRequest;
import com.yunshu.zhixue.module.student.service.WrongQuestionService;
import com.yunshu.zhixue.module.student.vo.WrongQuestionBatchResultVO;
import com.yunshu.zhixue.module.student.vo.WrongQuestionDetailVO;
import com.yunshu.zhixue.module.student.vo.WrongQuestionStatsVO;
import com.yunshu.zhixue.module.student.vo.WrongQuestionVO;
import com.yunshu.zhixue.security.AuthContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员端错题本（C06）。
 */
@RestController
@RequestMapping("/api/v1/student/wrong-questions")
@RequiredArgsConstructor
public class StudentWrongQuestionController {

    private final WrongQuestionService wrongQuestionService;

    @GetMapping
    public ApiResult<PageResult<WrongQuestionVO>> list(
            @RequestParam(required = false) String status,
            @RequestParam(name = "subject_id", required = false) Long subjectId,
            @RequestParam(name = "dimension_id", required = false) Long dimensionId,
            @RequestParam(name = "error_level", required = false) String errorLevel,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "10") long pageSize) {
        return ApiResult.ok(wrongQuestionService.list(AuthContext.currentId(), status, subjectId,
                dimensionId, errorLevel, page, pageSize));
    }

    @GetMapping("/stats")
    public ApiResult<WrongQuestionStatsVO> stats() {
        return ApiResult.ok(wrongQuestionService.stats(AuthContext.currentId()));
    }

    @GetMapping("/{wrongQuestionId}")
    public ApiResult<WrongQuestionDetailVO> detail(@PathVariable Long wrongQuestionId) {
        return ApiResult.ok(wrongQuestionService.detail(AuthContext.currentId(), wrongQuestionId));
    }

    @PatchMapping("/{wrongQuestionId}")
    public ApiResult<WrongQuestionVO> update(@PathVariable Long wrongQuestionId,
                                             @Valid @RequestBody WrongQuestionStatusRequest request) {
        return ApiResult.ok(wrongQuestionService.updateStatus(
                AuthContext.currentId(), wrongQuestionId, request.getStatus()));
    }

    @PostMapping("/batch")
    public ApiResult<WrongQuestionBatchResultVO> batch(
            @Valid @RequestBody WrongQuestionBatchRequest request) {
        return ApiResult.ok(wrongQuestionService.batch(AuthContext.currentId(), request));
    }
}
