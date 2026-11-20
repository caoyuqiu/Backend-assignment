package com.yunshu.zhixue.module.student.vo;

import lombok.Data;

import java.time.LocalDate;

@Data
public class PracticeTrendRow {
    private LocalDate date;
    private Long answeredCount;
    private Long correctCount;
}
