package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;

/**
 * 申诉详情中的题目信息。
 */
public record AppealQuestionVO(
        String id,
        String questionType,
        String stem,
        String referenceAnswer,
        String analysis,
        String dimensionId,
        String dimensionName,
        BigDecimal fullScore,
        BigDecimal passRatio
) {
}
