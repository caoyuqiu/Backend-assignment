package com.yunshu.zhixue.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.AdminUser;
import com.yunshu.zhixue.module.admin.entity.OperationLog;
import com.yunshu.zhixue.module.admin.mapper.AdminUserMapper;
import com.yunshu.zhixue.module.admin.mapper.OperationLogMapper;
import com.yunshu.zhixue.module.admin.vo.OperationLogVO;
import com.yunshu.zhixue.security.AuthContext;
import com.yunshu.zhixue.security.SessionData;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 操作日志：写入与查询。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperationLogService {

    private final OperationLogMapper operationLogMapper;
    private final AdminUserMapper adminUserMapper;

    /** 使用当前登录身份写日志（需要在 AuthInterceptor 之后调用）。 */
    public void record(String actionType, String objectType, String objectId,
                       String result, Map<String, Object> detail, HttpServletRequest request) {
        SessionData session = AuthContext.get();
        record(session == null ? null : session.id(),
                session == null ? null : session.roleCode(),
                actionType, objectType, objectId, result, detail, clientIp(request));
    }

    /** 显式指定操作人（用于登录等尚未建立会话的场景）。 */
    public void record(Long adminUserId, String roleCode, String actionType, String objectType,
                       String objectId, String result, Map<String, Object> detail, String ip) {
        try {
            OperationLog entry = new OperationLog();
            entry.setAdminUserId(adminUserId);
            entry.setAdminRoleCode(roleCode == null || roleCode.isBlank() ? "unknown" : roleCode);
            entry.setActionType(actionType);
            entry.setObjectType(objectType);
            entry.setObjectId(objectId);
            entry.setResult(result);
            entry.setIp(ip);
            entry.setDetail(detail);
            entry.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
            operationLogMapper.insert(entry);
        } catch (Exception e) {
            log.error("写入操作日志失败: {}", e.getMessage());
        }
    }

    public PageResult<OperationLogVO> list(Long adminUserId, String actionType, String objectType,
                                           String objectId, String result, String dateFrom, String dateTo,
                                           long page, long pageSize) {
        LambdaQueryWrapper<OperationLog> wrapper = new LambdaQueryWrapper<>();
        if (adminUserId != null) {
            wrapper.eq(OperationLog::getAdminUserId, adminUserId);
        }
        if (actionType != null && !actionType.isBlank()) {
            wrapper.like(OperationLog::getActionType, actionType.trim());
        }
        if (objectType != null && !objectType.isBlank()) {
            wrapper.eq(OperationLog::getObjectType, objectType.trim());
        }
        if (objectId != null && !objectId.isBlank()) {
            wrapper.eq(OperationLog::getObjectId, objectId.trim());
        }
        if (result != null && !result.isBlank()) {
            wrapper.eq(OperationLog::getResult, result.trim());
        }
        if (dateFrom != null && !dateFrom.isBlank()) {
            wrapper.ge(OperationLog::getCreatedAt, dayStartUtc(dateFrom));
        }
        if (dateTo != null && !dateTo.isBlank()) {
            wrapper.lt(OperationLog::getCreatedAt, dayStartUtc(dateTo).plusDays(1));
        }
        wrapper.orderByDesc(OperationLog::getCreatedAt);

        Page<OperationLog> resultPage = operationLogMapper.selectPage(new Page<>(page, pageSize), wrapper);
        Set<Long> adminIds = resultPage.getRecords().stream()
                .map(OperationLog::getAdminUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, AdminUser> admins = adminIds.isEmpty() ? Map.of()
                : adminUserMapper.selectBatchIds(adminIds).stream()
                        .collect(Collectors.toMap(AdminUser::getId, Function.identity()));
        return PageResult.from(resultPage, entry -> toVO(entry, admins.get(entry.getAdminUserId())));
    }

    public OperationLogVO detail(Long logId) {
        OperationLog entry = operationLogMapper.selectById(logId);
        if (entry == null) {
            throw new BizException(ErrorCode.OPERATION_LOG_NOT_FOUND);
        }
        AdminUser admin = entry.getAdminUserId() == null ? null
                : adminUserMapper.selectById(entry.getAdminUserId());
        return toVO(entry, admin);
    }

    public String clientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private OperationLogVO toVO(OperationLog entry, AdminUser admin) {
        return new OperationLogVO(
                String.valueOf(entry.getId()),
                entry.getAdminUserId() == null ? null : String.valueOf(entry.getAdminUserId()),
                admin == null ? null : admin.getUsername(),
                admin == null ? null : admin.getDisplayName(),
                entry.getAdminRoleCode(),
                entry.getActionType(),
                entry.getObjectType(),
                entry.getObjectId(),
                entry.getResult(),
                entry.getIp(),
                entry.getDetail(),
                entry.getCreatedAt() == null ? null : entry.getCreatedAt().toInstant(ZoneOffset.UTC)
        );
    }

    private static LocalDateTime dayStartUtc(String date) {
        LocalDate localDate = LocalDate.parse(date);
        return localDate.atStartOfDay(ZoneId.of("Asia/Shanghai"))
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
    }
}
