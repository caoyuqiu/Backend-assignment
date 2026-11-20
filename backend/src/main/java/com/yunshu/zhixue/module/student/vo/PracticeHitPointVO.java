package com.yunshu.zhixue.module.student.vo;

import java.math.BigDecimal;

public record PracticeHitPointVO(
        String content,
        BigDecimal score,
        boolean hit
) {
}
