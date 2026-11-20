package com.yunshu.zhixue.module.student.vo;

import com.yunshu.zhixue.module.publicapi.vo.SubjectVO;

import java.util.List;

public record QuestionBankSubjectDetailVO(
        SubjectVO subject,
        List<QuestionBankStageVO> stages
) {
}
