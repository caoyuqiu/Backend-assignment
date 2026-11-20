package com.yunshu.zhixue.module.admin.vo;

public record QuestionOptionVO(
        String id,
        String optionKey,
        String content,
        boolean isCorrect,
        int sortOrder
) {
}
