package com.yunshu.zhixue.module.student.controller;

import com.yunshu.zhixue.common.api.ApiResult;
import com.yunshu.zhixue.module.student.dto.PasswordChangeRequest;
import com.yunshu.zhixue.module.student.dto.RecordingConsentRequest;
import com.yunshu.zhixue.module.student.dto.StudentProfileUpdateRequest;
import com.yunshu.zhixue.module.student.service.StudentAccountSecurityService;
import com.yunshu.zhixue.module.student.service.StudentProfileService;
import com.yunshu.zhixue.module.student.vo.PasswordUpdatedVO;
import com.yunshu.zhixue.module.student.vo.RecordingConsentVO;
import com.yunshu.zhixue.module.student.vo.StudentProfileVO;
import com.yunshu.zhixue.security.AuthContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员个人中心接口（C10）。
 */
@RestController
@RequestMapping("/api/v1/student/profile")
@RequiredArgsConstructor
public class StudentProfileController {

    private final StudentProfileService studentProfileService;
    private final StudentAccountSecurityService accountSecurityService;

    @GetMapping
    public ApiResult<StudentProfileVO> profile() {
        return ApiResult.ok(studentProfileService.getProfile(AuthContext.currentId()));
    }

    @PatchMapping
    public ApiResult<StudentProfileVO> updateProfile(@Valid @RequestBody StudentProfileUpdateRequest request) {
        return ApiResult.ok(studentProfileService.updateProfile(AuthContext.currentId(), request));
    }

    @PutMapping("/password")
    public ApiResult<PasswordUpdatedVO> changePassword(
            @Valid @RequestBody PasswordChangeRequest request) {
        return ApiResult.ok(accountSecurityService.changePassword(AuthContext.currentId(), request));
    }

    @PatchMapping("/recording-consent")
    public ApiResult<RecordingConsentVO> updateRecordingConsent(
            @Valid @RequestBody RecordingConsentRequest request) {
        return ApiResult.ok(accountSecurityService.updateRecordingConsent(
                AuthContext.currentId(), request));
    }
}
