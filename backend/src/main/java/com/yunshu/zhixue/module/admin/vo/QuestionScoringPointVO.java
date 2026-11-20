package com.yunshu.zhixue.module.admin.vo;

import java.math.BigDecimal;

public record QuestionScoringPointVO(
        String id,
        String content,
        BigDecimal score,
        int sortOrder
) {
}
