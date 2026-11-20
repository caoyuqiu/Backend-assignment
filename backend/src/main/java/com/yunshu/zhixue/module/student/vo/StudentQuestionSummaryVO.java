package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;

/**
 * 学员端题目摘要，不包含正确答案、解析与参考答案。
 */
public record StudentQuestionSummaryVO(
        String id,
        String questionType,
        String difficulty,
        String dimensionId,
        String dimensionName,
        String stem,
        BigDecimal fullScore,
        BigDecimal passRatio,
        boolean practiced,
        Boolean lastCorrect
) {
}
