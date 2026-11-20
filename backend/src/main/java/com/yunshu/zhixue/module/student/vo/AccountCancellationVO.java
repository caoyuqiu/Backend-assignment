package com.yunshu.zhixue.module.student.vo;

import java.time.Instant;

public record AccountCancellationVO(
        String status,
        Instant cancelRequestedAt,
        Instant cancelEffectiveAt
) {
}
