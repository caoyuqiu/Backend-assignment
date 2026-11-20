package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.student.dto.StudentProfileUpdateRequest;
import com.yunshu.zhixue.module.student.entity.StudentAccount;
import com.yunshu.zhixue.module.student.mapper.StudentAccountMapper;
import com.yunshu.zhixue.module.student.vo.StudentProfileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * 个人中心资料（C10）：查看资料、修改昵称。
 */
@Service
@RequiredArgsConstructor
public class StudentProfileService {

    private final StudentAccountMapper studentAccountMapper;

    public StudentProfileVO getProfile(Long studentId) {
        return toVO(requireStudent(studentId));
    }

    @Transactional
    public StudentProfileVO updateProfile(Long studentId, StudentProfileUpdateRequest request) {
        StudentAccount student = requireStudent(studentId);
        String nickname = request.getNickname().trim();
        if (nickname.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "昵称不能为空");
        }
        studentAccountMapper.update(null, new UpdateWrapper<StudentAccount>()
                .eq("id", studentId)
                .set("nickname", nickname));
        student.setNickname(nickname);
        return toVO(student);
    }

    private StudentAccount requireStudent(Long studentId) {
        StudentAccount student = studentAccountMapper.selectById(studentId);
        if (student == null) {
            throw new BizException(ErrorCode.UNAUTHENTICATED);
        }
        return student;
    }

    private StudentProfileVO toVO(StudentAccount student) {
        return new StudentProfileVO(
                String.valueOf(student.getId()),
                maskPhone(student.getPhone()),
                student.getNickname(),
                student.getStatus(),
                student.getRecordingConsentStatus(),
                toInstant(student.getRecordingConsentUpdatedAt()),
                toInstant(student.getTermsAgreedAt()),
                toInstant(student.getCreatedAt()),
                toInstant(student.getLastLoginAt())
        );
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
