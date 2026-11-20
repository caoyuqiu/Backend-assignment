package com.yunshu.zhixue.module.student.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.module.student.dto.SmsCodeRequest;
import com.yunshu.zhixue.module.student.entity.SmsVerificationCode;
import com.yunshu.zhixue.module.student.mapper.SmsVerificationCodeMapper;
import com.yunshu.zhixue.module.student.vo.SmsCodeVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Set;

/**
 * 短信验证码（本地开发模式：不真正发送短信，统一校验固定验证码）。
 */
@Service
@RequiredArgsConstructor
public class SmsCodeService {

    private static final Set<String> SCENES = Set.of("register", "login", "reset_password", "bind_phone");
    private static final int EXPIRE_SECONDS = 300;
    private static final int SEND_INTERVAL_SECONDS = 60;
    private static final int DAILY_LIMIT = 10;
    private static final int MAX_ATTEMPTS = 5;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final SmsVerificationCodeMapper smsCodeMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.sms.fixed-code:123456}")
    private String fixedCode;

    @Transactional
    public SmsCodeVO send(SmsCodeRequest request, HttpServletRequest servletRequest) {
        String phone = request.getPhone().trim();
        String scene = normalizeScene(request.getScene());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDate today = LocalDate.now(BUSINESS_ZONE);

        SmsVerificationCode latest = smsCodeMapper.selectOne(
                new LambdaQueryWrapper<SmsVerificationCode>()
                        .eq(SmsVerificationCode::getPhone, phone)
                        .eq(SmsVerificationCode::getScene, scene)
                        .orderByDesc(SmsVerificationCode::getId)
                        .last("LIMIT 1"));
        if (latest != null && latest.getCreatedAt() != null
                && latest.getCreatedAt().isAfter(now.minusSeconds(SEND_INTERVAL_SECONDS))) {
            throw new BizException(ErrorCode.AUTH_SMS_TOO_FREQUENT);
        }
        Long todayCount = smsCodeMapper.selectCount(new LambdaQueryWrapper<SmsVerificationCode>()
                .eq(SmsVerificationCode::getPhone, phone)
                .eq(SmsVerificationCode::getRequestDate, today));
        if (todayCount != null && todayCount >= DAILY_LIMIT) {
            throw new BizException(ErrorCode.AUTH_SMS_DAILY_LIMIT);
        }

        SmsVerificationCode code = new SmsVerificationCode();
        code.setPhone(phone);
        code.setScene(scene);
        code.setCodeHash(passwordEncoder.encode(fixedCode));
        code.setRequestDate(today);
        code.setExpiresAt(now.plusSeconds(EXPIRE_SECONDS));
        code.setAttemptCount(0);
        code.setIp(clientIp(servletRequest));
        smsCodeMapper.insert(code);
        return new SmsCodeVO(EXPIRE_SECONDS, SEND_INTERVAL_SECONDS);
    }

    @Transactional
    public void verify(String phone, String scene, String code) {
        String normalizedScene = normalizeScene(scene);
        SmsVerificationCode record = smsCodeMapper.selectOne(
                new LambdaQueryWrapper<SmsVerificationCode>()
                        .eq(SmsVerificationCode::getPhone, phone.trim())
                        .eq(SmsVerificationCode::getScene, normalizedScene)
                        .isNull(SmsVerificationCode::getUsedAt)
                        .orderByDesc(SmsVerificationCode::getId)
                        .last("LIMIT 1"));
        if (record == null) {
            throw new BizException(ErrorCode.AUTH_SMS_CODE_INVALID, "请先获取短信验证码");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (record.getExpiresAt() == null || record.getExpiresAt().isBefore(now)) {
            throw new BizException(ErrorCode.AUTH_SMS_CODE_EXPIRED);
        }
        int attempts = record.getAttemptCount() == null ? 0 : record.getAttemptCount();
        if (attempts >= MAX_ATTEMPTS) {
            throw new BizException(ErrorCode.AUTH_SMS_CODE_INVALID);
        }
        if (!passwordEncoder.matches(code == null ? "" : code.trim(), record.getCodeHash())) {
            int nextAttempts = attempts + 1;
            smsCodeMapper.update(null, new UpdateWrapper<SmsVerificationCode>()
                    .eq("id", record.getId())
                    .set("attempt_count", nextAttempts)
                    .set("used_at", nextAttempts >= MAX_ATTEMPTS ? now : null));
            throw new BizException(ErrorCode.AUTH_SMS_CODE_INVALID);
        }
        smsCodeMapper.update(null, new UpdateWrapper<SmsVerificationCode>()
                .eq("id", record.getId())
                .set("used_at", now));
    }

    private static String normalizeScene(String scene) {
        String value = scene == null ? "" : scene.trim();
        if (!SCENES.contains(value)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "验证码场景不合法");
        }
        return value;
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
