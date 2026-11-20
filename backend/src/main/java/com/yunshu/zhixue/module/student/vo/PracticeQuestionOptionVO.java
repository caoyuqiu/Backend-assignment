package com.yunshu.zhixue.module.student.vo;

/**
 * 结果回顾中的选项（含是否正确）。
 */
public record PracticeQuestionOptionVO(
        String key,
        String content,
        boolean correct
) {
}
