package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.api.PageResult;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.admin.entity.StudentMessage;
import com.yunshu.zhixue.module.admin.mapper.StudentMessageMapper;
import com.yunshu.zhixue.module.student.vo.MessageReadVO;
import com.yunshu.zhixue.module.student.vo.StudentMessageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 学员端消息中心（C11）。
 */
@Service
@RequiredArgsConstructor
public class StudentMessageService {

    private static final Set<String> MESSAGE_TYPES = Set.of("appeal_result", "interview_report", "system");

    private final StudentMessageMapper messageMapper;

    public PageResult<StudentMessageVO> list(Long studentId, Boolean isRead, String messageType,
                                             long page, long pageSize) {
        LambdaQueryWrapper<StudentMessage> wrapper = new LambdaQueryWrapper<StudentMessage>()
                .eq(StudentMessage::getStudentId, studentId);
        if (isRead != null) {
            wrapper.eq(StudentMessage::getIsRead, isRead ? 1 : 0);
        }
        if (messageType != null && !messageType.isBlank()) {
            String normalized = messageType.trim();
            if (!MESSAGE_TYPES.contains(normalized)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "message_type 不合法");
            }
            wrapper.eq(StudentMessage::getMessageType, normalized);
        }
        wrapper.orderByDesc(StudentMessage::getCreatedAt);
        Page<StudentMessage> result = messageMapper.selectPage(
                new Page<>(Math.max(1, page), Math.min(100, Math.max(1, pageSize))), wrapper);
        return PageResult.from(result, this::toVO);
    }

    public long unreadCount(Long studentId) {
        Long count = messageMapper.selectCount(new LambdaQueryWrapper<StudentMessage>()
                .eq(StudentMessage::getStudentId, studentId)
                .eq(StudentMessage::getIsRead, 0));
        return count == null ? 0 : count;
    }

    public StudentMessageVO detail(Long studentId, Long messageId) {
        return toVO(requireMessage(studentId, messageId));
    }

    public MessageReadVO markRead(Long studentId, Long messageId) {
        StudentMessage message = requireMessage(studentId, messageId);
        if (Integer.valueOf(1).equals(message.getIsRead())) {
            return new MessageReadVO(String.valueOf(message.getId()), true,
                    toInstant(message.getReadAt()));
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        messageMapper.update(null, new UpdateWrapper<StudentMessage>()
                .eq("id", messageId)
                .set("is_read", 1)
                .set("read_at", now));
        return new MessageReadVO(String.valueOf(messageId), true, toInstant(now));
    }

    public Map<String, Object> markAllRead(Long studentId) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        int updated = messageMapper.update(null, new UpdateWrapper<StudentMessage>()
                .eq("student_id", studentId)
                .eq("is_read", 0)
                .set("is_read", 1)
                .set("read_at", now));
        return Map.of("updated_count", updated);
    }

    private StudentMessage requireMessage(Long studentId, Long messageId) {
        StudentMessage message = messageMapper.selectById(messageId);
        if (message == null || !Objects.equals(message.getStudentId(), studentId)) {
            throw new BizException(ErrorCode.MESSAGE_NOT_FOUND);
        }
        return message;
    }

    private StudentMessageVO toVO(StudentMessage message) {
        return new StudentMessageVO(
                String.valueOf(message.getId()),
                message.getMessageType(),
                message.getTitle(),
                message.getContent(),
                message.getRelatedType(),
                message.getRelatedId() == null ? null : String.valueOf(message.getRelatedId()),
                Integer.valueOf(1).equals(message.getIsRead()),
                toInstant(message.getReadAt()),
                toInstant(message.getCreatedAt())
        );
    }

    private static java.time.Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
