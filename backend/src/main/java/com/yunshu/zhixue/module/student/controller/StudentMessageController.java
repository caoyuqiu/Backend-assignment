package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.module.student.service.StudentMessageService;
import com.yunshu.zhixue.module.student.vo.MessageReadVO;
import com.yunshu.zhixue.module.student.vo.StudentMessageVO;
import com.yunshu.zhixue.security.AuthContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 学员端消息中心（C11）。
 */
@RestController
@RequestMapping("/api/v1/student/messages")
@RequiredArgsConstructor
public class StudentMessageController {

    private final StudentMessageService messageService;

    @GetMapping
    public ApiResult<PageResult<StudentMessageVO>> list(
            @RequestParam(name = "is_read", required = false) Boolean isRead,
            @RequestParam(name = "message_type", required = false) String messageType,
            @RequestParam(name = "page", defaultValue = "1") long page,
            @RequestParam(name = "page_size", defaultValue = "10") long pageSize) {
        return ApiResult.ok(messageService.list(AuthContext.currentId(), isRead, messageType,
                page, pageSize));
    }

    @GetMapping("/unread-count")
    public ApiResult<Map<String, Object>> unreadCount() {
        return ApiResult.ok(Map.of("unread_count", messageService.unreadCount(AuthContext.currentId())));
    }

    @GetMapping("/{messageId}")
    public ApiResult<StudentMessageVO> detail(@PathVariable Long messageId) {
        return ApiResult.ok(messageService.detail(AuthContext.currentId(), messageId));
    }

    @PatchMapping("/{messageId}/read")
    public ApiResult<MessageReadVO> markRead(@PathVariable Long messageId) {
        return ApiResult.ok(messageService.markRead(AuthContext.currentId(), messageId));
    }

    @PostMapping("/read-all")
    public ApiResult<Map<String, Object>> markAllRead() {
        return ApiResult.ok(messageService.markAllRead(AuthContext.currentId()));
    }
}
