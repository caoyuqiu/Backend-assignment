package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

public record RecordingConsentVO(
        String recordingConsentStatus,
        Instant recordingConsentUpdatedAt
) {
}
