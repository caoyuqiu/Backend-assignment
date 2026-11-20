package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 练习题目，不包含正确答案、解析与参考答案。
 */
public record PracticeQuestionVO(
        String id,
        String questionType,
        String stem,
        List<StudentQuestionOptionVO> options,
        BigDecimal fullScore,
        BigDecimal passRatio,
        String difficulty,
        String dimensionId,
        String dimensionName,
        int questionOrder
) {
}
