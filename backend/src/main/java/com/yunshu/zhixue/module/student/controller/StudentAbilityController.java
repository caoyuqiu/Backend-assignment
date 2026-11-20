package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.student.service.StudentAbilityService;
import com.yunshu.zhixue.module.student.vo.AbilityOverviewVO;
import com.yunshu.zhixue.module.student.vo.AbilityRecommendationVO;
import com.yunshu.zhixue.security.AuthContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员端能力中心（C09）。
 */
@RestController
@RequestMapping("/api/v1/student/ability")
@RequiredArgsConstructor
public class StudentAbilityController {

    private final StudentAbilityService abilityService;

    @GetMapping("/overview")
    public ApiResult<AbilityOverviewVO> overview(
            @RequestParam(name = "subject_id", required = false) Long subjectId) {
        return ApiResult.ok(abilityService.overview(AuthContext.currentId(), subjectId));
    }

    @GetMapping("/dimensions/{dimensionId}/recommendations")
    public ApiResult<AbilityRecommendationVO> recommendations(
            @PathVariable Long dimensionId,
            @RequestParam(name = "subject_id", required = false) Long subjectId) {
        return ApiResult.ok(abilityService.recommendations(dimensionId, subjectId));
    }
}
