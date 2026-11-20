package com.yunshu.zhixue.module.student.vo;

import java.util.List;

public record InterviewStartVO(
        InterviewSessionVO session,
        List<InterviewQuestionVO> questions,
        InterviewQuotaVO quota,
        boolean replayed
) {
}
