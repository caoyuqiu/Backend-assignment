package com.yunshu.zhixue.module.student.vo;

import java.util.List;

public record InterviewConfigVO(
        List<InterviewSubjectOptionVO> subjects,
        List<String> difficulties,
        List<Integer> questionCounts,
        InterviewQuotaVO quota,
        String recordingConsentStatus
) {
}
