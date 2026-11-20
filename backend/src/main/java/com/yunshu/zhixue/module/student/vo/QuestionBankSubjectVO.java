package com.yunshu.zhixue.module.student.vo;

import com.yunshu.zhixue.module.publicapi.vo.SubjectVO;

public record QuestionBankSubjectVO(
        SubjectVO subject,
        long publishedQuestionCount,
        long practicedQuestionCount,
        int progressPercent
) {
}
