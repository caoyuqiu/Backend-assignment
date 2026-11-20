package com.yunshu.zhixue.module.admin.vo;

import java.util.List;

/**
 * 批改复核详情。
 */
public record AppealDetailVO(
        AppealVO appeal,
        AppealStudentVO student,
        QuestionSnapshotVO questionSnapshot,
        AppealPracticeAnswerVO practiceAnswer,
        AppealGradingVO grading,
        List<AppealScoringPointVO> scoringPoints
) {
}
