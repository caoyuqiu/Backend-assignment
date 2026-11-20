package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.admin.dto.AbilityDimensionUpdateRequest;
import com.yunshu.zhixue.module.admin.service.AbilityDimensionService;
import com.yunshu.zhixue.module.admin.vo.AbilityDimensionAdminVO;
import com.yunshu.zhixue.security.PermissionCode;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 能力维度管理接口（A09）。
 */
@RestController
@RequestMapping("/api/v1/admin/ability-dimensions")
@RequiredArgsConstructor
public class AbilityDimensionController {

    private final AbilityDimensionService abilityDimensionService;

    @GetMapping
    @RequirePermission(PermissionCode.ABILITY_DIMENSION_MANAGE)
    public ApiResult<List<AbilityDimensionAdminVO>> list() {
        return ApiResult.ok(abilityDimensionService.list());
    }

    @PutMapping("/{dimensionId}")
    @RequirePermission(PermissionCode.ABILITY_DIMENSION_MANAGE)
    public ApiResult<AbilityDimensionAdminVO> update(@PathVariable Long dimensionId,
                                                     @Valid @RequestBody AbilityDimensionUpdateRequest request,
                                                     HttpServletRequest servletRequest) {
        return ApiResult.ok(abilityDimensionService.update(dimensionId, request, servletRequest));
    }
}
