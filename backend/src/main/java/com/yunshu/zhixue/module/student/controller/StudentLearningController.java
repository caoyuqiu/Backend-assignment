package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.student.dto.LearningStateRequest;
import com.yunshu.zhixue.module.student.service.StudentLearningService;
import com.yunshu.zhixue.module.student.vo.LearningFootprintVO;
import com.yunshu.zhixue.module.student.vo.LearningRouteSummaryVO;
import com.yunshu.zhixue.module.student.vo.LearningStateVO;
import com.yunshu.zhixue.module.student.vo.LearningSubjectOverviewVO;
import com.yunshu.zhixue.module.student.vo.StudentCourseVO;
import com.yunshu.zhixue.module.student.vo.StudentRouteDetailVO;
import com.yunshu.zhixue.security.AuthContext;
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

import java.util.List;

/**
 * 学员端学习路线与课程学习接口（C03）。
 */
@RestController
@RequestMapping("/api/v1/student/learning")
@RequiredArgsConstructor
public class StudentLearningController {

    private final StudentLearningService learningService;

    @GetMapping("/subjects")
    public ApiResult<List<LearningSubjectOverviewVO>> subjects() {
        return ApiResult.ok(learningService.subjects(AuthContext.currentId()));
    }

    @GetMapping("/routes")
    public ApiResult<List<LearningRouteSummaryVO>> routes(@RequestParam(name = "subject_id") Long subjectId) {
        return ApiResult.ok(learningService.routes(AuthContext.currentId(), subjectId));
    }

    @GetMapping("/routes/{routeId}")
    public ApiResult<StudentRouteDetailVO> routeDetail(@PathVariable Long routeId) {
        return ApiResult.ok(learningService.routeDetail(AuthContext.currentId(), routeId));
    }

    @GetMapping("/courses/{courseId}")
    public ApiResult<StudentCourseVO> courseDetail(@PathVariable Long courseId) {
        return ApiResult.ok(learningService.courseDetail(AuthContext.currentId(), courseId));
    }

    @PostMapping("/courses/{courseId}/footprints")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<LearningFootprintVO> recordFootprint(@PathVariable Long courseId) {
        return ApiResult.ok(learningService.recordFootprint(AuthContext.currentId(), courseId));
    }

    @PutMapping("/courses/{courseId}/learning-state")
    public ApiResult<LearningStateVO> updateLearningState(@PathVariable Long courseId,
                                                          @Valid @RequestBody LearningStateRequest request) {
        return ApiResult.ok(learningService.updateLearningState(AuthContext.currentId(), courseId, request));
    }
}
