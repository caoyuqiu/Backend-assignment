package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.admin.dto.DimensionMappingCreateRequest;
import com.yunshu.zhixue.module.admin.dto.DimensionMappingOrderRequest;
import com.yunshu.zhixue.module.admin.service.DimensionMappingService;
import com.yunshu.zhixue.module.admin.vo.DimensionMappingListVO;
import com.yunshu.zhixue.module.admin.vo.DimensionMappingVO;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 维度→内容映射接口（A10）。
 */
@RestController
@RequestMapping("/api/v1/admin/dimension-mappings")
@RequiredArgsConstructor
public class DimensionMappingController {

    private final DimensionMappingService dimensionMappingService;

    @GetMapping
    @RequirePermission(PermissionCode.DIMENSION_MAPPING_MANAGE)
    public ApiResult<DimensionMappingListVO> list(
            @RequestParam(name = "dimension_id", required = false) Long dimensionId,
            @RequestParam(name = "target_type", required = false) String targetType) {
        return ApiResult.ok(dimensionMappingService.list(dimensionId, targetType));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission(PermissionCode.DIMENSION_MAPPING_MANAGE)
    public ApiResult<DimensionMappingVO> create(@Valid @RequestBody DimensionMappingCreateRequest request,
                                                HttpServletRequest servletRequest) {
        return ApiResult.ok(dimensionMappingService.create(request, servletRequest));
    }

    @PutMapping("/{mappingId}")
    @RequirePermission(PermissionCode.DIMENSION_MAPPING_MANAGE)
    public ApiResult<DimensionMappingVO> updateOrder(@PathVariable Long mappingId,
                                                     @Valid @RequestBody DimensionMappingOrderRequest request,
                                                     HttpServletRequest servletRequest) {
        return ApiResult.ok(dimensionMappingService.updateOrder(mappingId, request, servletRequest));
    }

    @DeleteMapping("/{mappingId}")
    @RequirePermission(PermissionCode.DIMENSION_MAPPING_MANAGE)
    public ApiResult<Map<String, Object>> delete(@PathVariable Long mappingId,
                                                 HttpServletRequest servletRequest) {
        return ApiResult.ok(dimensionMappingService.delete(mappingId, servletRequest));
    }
}
