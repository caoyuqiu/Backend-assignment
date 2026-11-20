package com.yunshu.zhixue.module.student.vo;

public record InterviewFinishVO(
        InterviewSessionVO session,
        InterviewReportVO report,
        String message
) {
}
