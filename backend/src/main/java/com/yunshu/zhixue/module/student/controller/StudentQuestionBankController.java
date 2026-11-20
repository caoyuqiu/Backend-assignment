package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.student.service.StudentQuestionBankService;
import com.yunshu.zhixue.module.student.vo.QuestionBankSubjectDetailVO;
import com.yunshu.zhixue.module.student.vo.QuestionBankSubjectVO;
import com.yunshu.zhixue.module.student.vo.StudentQuestionDetailVO;
import com.yunshu.zhixue.module.student.vo.StudentQuestionSummaryVO;
import com.yunshu.zhixue.security.AuthContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 学员端题库中心（C04）。
 */
@RestController
@RequestMapping("/api/v1/student/question-bank")
@RequiredArgsConstructor
public class StudentQuestionBankController {

    private final StudentQuestionBankService questionBankService;

    @GetMapping("/subjects")
    public ApiResult<List<QuestionBankSubjectVO>> subjects() {
        return ApiResult.ok(questionBankService.subjects(AuthContext.currentId()));
    }

    @GetMapping("/subjects/{subjectId}")
    public ApiResult<QuestionBankSubjectDetailVO> subjectDetail(@PathVariable Long subjectId) {
        return ApiResult.ok(questionBankService.subjectDetail(AuthContext.currentId(), subjectId));
    }

    @GetMapping("/stages/{stageId}/questions")
    public ApiResult<PageResult<StudentQuestionSummaryVO>> questions(
            @PathVariable Long stageId,
            @RequestParam(name = "dimension_id", required = false) Long dimensionId,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(questionBankService.questions(AuthContext.currentId(), stageId, dimensionId, page, pageSize));
    }

    @GetMapping("/questions/{questionId}")
    public ApiResult<StudentQuestionDetailVO> questionDetail(@PathVariable Long questionId) {
        return ApiResult.ok(questionBankService.questionDetail(questionId));
    }
}
