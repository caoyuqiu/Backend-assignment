package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.student.dto.AccountCancellationRequest;
import com.yunshu.zhixue.module.student.dto.AccountCancellationRevokeRequest;
import com.yunshu.zhixue.module.student.dto.PasswordChangeRequest;
import com.yunshu.zhixue.module.student.dto.RecordingConsentRequest;
import com.yunshu.zhixue.module.student.entity.StudentAccount;
import com.yunshu.zhixue.module.student.mapper.StudentAccountMapper;
import com.yunshu.zhixue.module.student.vo.AccountCancellationVO;
import com.yunshu.zhixue.module.student.vo.PasswordUpdatedVO;
import com.yunshu.zhixue.module.student.vo.RecordingConsentVO;
import com.yunshu.zhixue.security.AuthContext;
import com.yunshu.zhixue.security.SessionManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * C10 安全与合规能力：修改密码、录音授权、注销与到期数据清理。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudentAccountSecurityService {

    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,32}$");
    private static final Set<String> CONSENT_STATUS = Set.of("allowed", "withdrawn");
    private static final int CANCEL_COOLING_DAYS = 30;

    private final StudentAccountMapper studentAccountMapper;
    private final PasswordEncoder passwordEncoder;
    private final SessionManager sessionManager;
    private final SmsCodeService smsCodeService;
    private final JdbcTemplate jdbcTemplate;

    @Transactional
    public PasswordUpdatedVO changePassword(Long studentId, PasswordChangeRequest request) {
        StudentAccount student = requireStudent(studentId);
        if (!passwordEncoder.matches(request.getOldPassword(), student.getPasswordHash())) {
            throw new BizException(ErrorCode.AUTH_PASSWORD_MISMATCH);
        }
        String newPassword = request.getNewPassword();
        if (!PASSWORD_PATTERN.matcher(newPassword == null ? "" : newPassword).matches()) {
            throw new BizException(ErrorCode.AUTH_PASSWORD_TOO_WEAK,
                    "新密码需为 8—32 位，且同时包含字母和数字");
        }
        if (passwordEncoder.matches(newPassword, student.getPasswordHash())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "新密码不能与原密码相同");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        studentAccountMapper.update(null, new UpdateWrapper<StudentAccount>()
                .eq("id", studentId)
                .set("password_hash", passwordEncoder.encode(newPassword))
                .set("password_updated_at", now));
        sessionManager.deleteAllForStudent(studentId, AuthContext.currentToken());
        return new PasswordUpdatedVO(toInstant(now));
    }

    @Transactional
    public RecordingConsentVO updateRecordingConsent(Long studentId, RecordingConsentRequest request) {
        StudentAccount student = requireStudent(studentId);
        String status = request.getStatus() == null ? "" : request.getStatus().trim();
        if (!CONSENT_STATUS.contains(status)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "录音授权状态只能为 allowed 或 withdrawn");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        studentAccountMapper.update(null, new UpdateWrapper<StudentAccount>()
                .eq("id", studentId)
                .set("recording_consent_status", status)
                .set("recording_consent_updated_at", now));
        return new RecordingConsentVO(status, toInstant(now));
    }

    @Transactional
    public AccountCancellationVO requestCancellation(Long studentId, AccountCancellationRequest request) {
        StudentAccount student = requireStudent(studentId);
        if ("cancelling".equals(student.getStatus())) {
            throw new BizException(ErrorCode.ACCOUNT_CANCEL_ALREADY_REQUESTED);
        }
        if (!passwordEncoder.matches(request.getPassword(), student.getPasswordHash())) {
            throw new BizException(ErrorCode.AUTH_PASSWORD_MISMATCH);
        }
        if (!"CANCEL".equals(request.getConfirmation())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请输入 CANCEL 确认注销");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime effectiveAt = now.plusDays(CANCEL_COOLING_DAYS);
        studentAccountMapper.update(null, new UpdateWrapper<StudentAccount>()
                .eq("id", studentId)
                .set("status", "cancelling")
                .set("cancel_requested_at", now)
                .set("cancel_effective_at", effectiveAt));
        sessionManager.deleteAllForStudent(studentId, null);
        return new AccountCancellationVO("cancelling", toInstant(now), toInstant(effectiveAt));
    }

    @Transactional
    public AccountCancellationVO revokeCancellation(AccountCancellationRevokeRequest request) {
        String phone = request.getPhone() == null ? "" : request.getPhone().trim();
        StudentAccount student = studentAccountMapper.selectOne(
                new LambdaQueryWrapper<StudentAccount>().eq(StudentAccount::getPhone, phone));
        if (student == null || !"cancelling".equals(student.getStatus())) {
            throw new BizException(ErrorCode.ACCOUNT_CANCEL_NOT_REQUESTED);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (student.getCancelEffectiveAt() != null && !student.getCancelEffectiveAt().isAfter(now)) {
            throw new BizException(ErrorCode.ACCOUNT_CANCEL_REVOKE_EXPIRED);
        }
        smsCodeService.verify(phone, "login", request.getSmsCode());
        studentAccountMapper.update(null, new UpdateWrapper<StudentAccount>()
                .eq("id", student.getId())
                .set("status", "active")
                .set("cancel_requested_at", null)
                .set("cancel_effective_at", null));
        return new AccountCancellationVO("active", null, null);
    }

    /**
     * 每日清理已过 30 天冷静期的注销账号。
     */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanupExpiredCancellations() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        List<StudentAccount> students = studentAccountMapper.selectList(
                new LambdaQueryWrapper<StudentAccount>()
                        .eq(StudentAccount::getStatus, "cancelling")
                        .isNotNull(StudentAccount::getCancelEffectiveAt)
                        .le(StudentAccount::getCancelEffectiveAt, now));
        for (StudentAccount student : students) {
            try {
                deleteStudentData(student);
                log.info("已清理注销学员数据 studentId={}", student.getId());
            } catch (Exception e) {
                log.error("清理注销学员数据失败 studentId={}", student.getId(), e);
            }
        }
    }

    private void deleteStudentData(StudentAccount student) {
        Long studentId = student.getId();
        jdbcTemplate.update("DELETE FROM appeals WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE pa FROM practice_answers pa "
                + "JOIN practice_sessions ps ON pa.practice_session_id = ps.id "
                + "WHERE ps.student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM practice_sessions WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM short_answer_gradings WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM student_practice_attempts WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM student_practiced_questions WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM wrong_questions WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE rd FROM interview_report_dimensions rd "
                + "JOIN interview_reports r ON rd.report_id = r.id WHERE r.student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM interview_reports WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE q FROM interview_session_questions q "
                + "JOIN interview_sessions s ON q.interview_session_id = s.id WHERE s.student_id = ?",
                studentId);
        jdbcTemplate.update("DELETE FROM interview_sessions WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM interview_recordings WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM student_messages WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM course_learning_records WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM learning_footprints WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM student_learning_events WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM student_login_logs WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM student_page_views WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM student_oauth_accounts WHERE student_id = ?", studentId);
        jdbcTemplate.update("DELETE FROM student_password_reset_tokens WHERE student_id = ?", studentId);
        if (student.getPhone() != null) {
            jdbcTemplate.update("DELETE FROM sms_verification_codes WHERE phone = ?", student.getPhone());
        }
        jdbcTemplate.update("DELETE FROM students WHERE id = ?", studentId);
    }

    private StudentAccount requireStudent(Long studentId) {
        StudentAccount student = studentAccountMapper.selectById(studentId);
        if (student == null) {
            throw new BizException(ErrorCode.UNAUTHENTICATED);
        }
        return student;
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
