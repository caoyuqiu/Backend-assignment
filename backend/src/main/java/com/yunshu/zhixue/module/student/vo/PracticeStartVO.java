package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;
import java.util.List;

public record PracticeStartVO(
        String practiceTicket,
        String clientSessionKey,
        String mode,
        String subjectId,
        String stageId,
        Instant startedAt,
        Instant expiresAt,
        int startIndex,
        int practicedCount,
        int stageQuestionCount,
        PracticeQuotaVO shortAnswerQuota,
        List<PracticeQuestionVO> questions,
        List<PracticeAnswerStateVO> answers
) {
}
