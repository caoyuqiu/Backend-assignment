package com.yunshu.zhixue.module.student.vo;

public record PracticeTrendVO(
        String date,
        long answeredCount,
        long correctCount
) {
}
