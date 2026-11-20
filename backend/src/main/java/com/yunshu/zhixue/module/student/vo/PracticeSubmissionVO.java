package com.yunshu.zhixue.module.student.vo;

/**
 * 交卷结果。
 */
public record PracticeSubmissionVO(
        PracticeSessionSummaryVO session,
        boolean replayed
) {
}
