package com.yunshu.zhixue.module.admin.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 申诉详情中的题目快照，优先取作答时的快照。
 */
public record QuestionSnapshotVO(
        String questionId,
        String questionType,
        String dimensionId,
        String dimensionName,
        String stem,
        List<SnapshotOptionVO> options,
        Object correctAnswer,
        String analysis,
        String referenceAnswer,
        BigDecimal fullScore,
        BigDecimal passRatio
) {
}
