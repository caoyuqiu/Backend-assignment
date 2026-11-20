package com.yunshu.zhixue.module.admin.vo;

import java.math.BigDecimal;

/**
 * 申诉详情中的采分点及命中情况。
 */
public record AppealScoringPointVO(
        String content,
        BigDecimal score,
        Boolean hit
) {
}
