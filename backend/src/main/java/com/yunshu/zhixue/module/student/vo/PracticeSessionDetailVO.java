package com.yunshu.zhixue.module.student.vo;

import java.util.List;

/**
 * 练习结果详情。
 */
public record PracticeSessionDetailVO(
        PracticeSessionSummaryVO session,
        List<PracticeAnswerDetailVO> answers,
        List<PracticeWeakDimensionVO> weakDimensions
) {
}
