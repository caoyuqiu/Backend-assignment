package com.yunshu.zhixue.module.student.vo;

import java.util.List;

/**
 * 批量错题操作结果。
 */
public record WrongQuestionBatchResultVO(
        int successCount,
        int failedCount,
        List<FailedItem> failedItems
) {
    public record FailedItem(String wrongQuestionId, String code, String message) {
    }
}
