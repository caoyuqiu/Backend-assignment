package com.yunshu.zhixue.module.student.vo;

import java.util.List;

public record InterviewSessionDetailVO(
        InterviewSessionVO session,
        List<InterviewQuestionVO> questions,
        InterviewQuotaVO quota,
        boolean expired,
        InterviewReportVO report
) {
}
