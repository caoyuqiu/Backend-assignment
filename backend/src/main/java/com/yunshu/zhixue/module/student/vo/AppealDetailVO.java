package com.yunshu.zhixue.module.student.vo;

/**
 * 申诉详情。
 */
public record AppealDetailVO(
        AppealVO appeal,
        AppealQuestionVO question,
        AppealGradingVO grading,
        PracticeAnswerDetailVO practiceAnswer
) {
}
