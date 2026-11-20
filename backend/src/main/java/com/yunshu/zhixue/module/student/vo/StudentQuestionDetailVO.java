package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 学员端题目详情，不返回正确答案、解析、参考答案与选项正确标记。
 */
public record StudentQuestionDetailVO(
        String id,
        String questionType,
        String difficulty,
        String dimensionId,
        String dimensionName,
        String stem,
        BigDecimal fullScore,
        BigDecimal passRatio,
        List<StudentQuestionOptionVO> options
) {
}
