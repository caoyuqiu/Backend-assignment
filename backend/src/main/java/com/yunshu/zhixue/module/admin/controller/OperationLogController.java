package com.yunshu.zhixue.module.admin.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.admin.service.OperationLogService;
import com.yunshu.zhixue.module.admin.vo.OperationLogVO;
import com.yunshu.zhixue.security.PermissionCode;
import com.yunshu.zhixue.security.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志接口（A13）：只读。
 */
@RestController
@RequestMapping("/api/v1/admin/operation-logs")
@RequiredArgsConstructor
public class OperationLogController {

    private final OperationLogService operationLogService;

    @GetMapping
    @RequirePermission(PermissionCode.OPERATION_LOG_VIEW)
    public ApiResult<PageResult<OperationLogVO>> list(
            @RequestParam(name = "admin_user_id", required = false) Long adminUserId,
            @RequestParam(name = "action_type", required = false) String actionType,
            @RequestParam(name = "object_type", required = false) String objectType,
            @RequestParam(name = "object_id", required = false) String objectId,
            @RequestParam(required = false) String result,
            @RequestParam(name = "date_from", required = false) String dateFrom,
            @RequestParam(name = "date_to", required = false) String dateTo,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return ApiResult.ok(operationLogService.list(adminUserId, actionType, objectType, objectId,
                result, dateFrom, dateTo, page, pageSize));
    }

    @GetMapping("/{logId}")
    @RequirePermission(PermissionCode.OPERATION_LOG_VIEW)
    public ApiResult<OperationLogVO> detail(@PathVariable Long logId) {
        return ApiResult.ok(operationLogService.detail(logId));
    }
}
