package com.yunshu.zhixue.module.student.vo;

/**
 * 错题详情与最近一次作答。
 */
public record WrongQuestionDetailVO(
        WrongQuestionVO wrongQuestion,
        PracticeAnswerDetailVO latestAnswer
) {
}
