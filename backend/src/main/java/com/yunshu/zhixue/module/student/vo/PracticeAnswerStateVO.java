package com.yunshu.zhixue.module.student.vo;

/**
 * 进行中练习的已答题状态，用于刷新/重新进入后恢复回顾。
 */
public record PracticeAnswerStateVO(
        String questionId,
        Object answer,
        PracticeGradeVO result
) {
}
