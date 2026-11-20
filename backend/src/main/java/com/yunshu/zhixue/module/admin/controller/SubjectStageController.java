package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.admin.dto.StageCreateRequest;
import com.yunshu.zhixue.module.admin.dto.StageOrderRequest;
import com.yunshu.zhixue.module.admin.dto.StageUpdateRequest;
import com.yunshu.zhixue.module.admin.dto.SubjectOrderRequest;
import com.yunshu.zhixue.module.admin.dto.SubjectUpdateRequest;
import com.yunshu.zhixue.module.admin.service.SubjectStageService;
import com.yunshu.zhixue.module.admin.vo.StageAdminVO;
import com.yunshu.zhixue.module.admin.vo.SubjectAdminVO;
import com.yunshu.zhixue.security.PermissionCode;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 学科与阶段管理接口（A03）。
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class SubjectStageController {

    private final SubjectStageService subjectStageService;

    @GetMapping("/subjects")
    @RequirePermission(PermissionCode.SUBJECT_MANAGE)
    public ApiResult<List<SubjectAdminVO>> subjects() {
        return ApiResult.ok(subjectStageService.listSubjects());
    }

    @PutMapping("/subjects/order")
    @RequirePermission(PermissionCode.SUBJECT_MANAGE)
    public ApiResult<List<SubjectAdminVO>> reorderSubjects(@Valid @RequestBody SubjectOrderRequest request,
                                                           HttpServletRequest servletRequest) {
        return ApiResult.ok(subjectStageService.reorderSubjects(request, servletRequest));
    }

    @PutMapping("/subjects/{subjectId}")
    @RequirePermission(PermissionCode.SUBJECT_MANAGE)
    public ApiResult<SubjectAdminVO> updateSubject(@PathVariable Long subjectId,
                                                   @Valid @RequestBody SubjectUpdateRequest request,
                                                   HttpServletRequest servletRequest) {
        return ApiResult.ok(subjectStageService.updateSubject(subjectId, request, servletRequest));
    }

    @GetMapping("/subjects/{subjectId}/stages")
    @RequirePermission(PermissionCode.STAGE_MANAGE)
    public ApiResult<List<StageAdminVO>> stages(@PathVariable Long subjectId) {
        return ApiResult.ok(subjectStageService.listStages(subjectId));
    }

    @PostMapping("/subjects/{subjectId}/stages")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(PermissionCode.STAGE_MANAGE)
    public ApiResult<StageAdminVO> createStage(@PathVariable Long subjectId,
                                               @Valid @RequestBody StageCreateRequest request,
                                               HttpServletRequest servletRequest) {
        return ApiResult.ok(subjectStageService.createStage(subjectId, request, servletRequest));
    }

    @PutMapping("/subjects/{subjectId}/stages/order")
    @RequirePermission(PermissionCode.STAGE_MANAGE)
    public ApiResult<List<StageAdminVO>> reorderStages(@PathVariable Long subjectId,
                                                       @Valid @RequestBody StageOrderRequest request,
                                                       HttpServletRequest servletRequest) {
        return ApiResult.ok(subjectStageService.reorderStages(subjectId, request, servletRequest));
    }

    @PutMapping("/stages/{stageId}")
    @RequirePermission(PermissionCode.STAGE_MANAGE)
    public ApiResult<StageAdminVO> updateStage(@PathVariable Long stageId,
                                               @Valid @RequestBody StageUpdateRequest request,
                                               HttpServletRequest servletRequest) {
        return ApiResult.ok(subjectStageService.updateStage(stageId, request, servletRequest));
    }

    @DeleteMapping("/stages/{stageId}")
    @RequirePermission(PermissionCode.STAGE_MANAGE)
    public ApiResult<Map<String, Object>> deleteStage(@PathVariable Long stageId,
                                                      HttpServletRequest servletRequest) {
        return ApiResult.ok(subjectStageService.deleteStage(stageId, servletRequest));
    }
}
