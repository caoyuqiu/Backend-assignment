package com.yunshu.zhixue.module.student.vo;

import java.util.List;

public record InterviewSubjectOptionVO(
        String id,
        String name,
        String description,
        long publishedQuestionCount,
        List<String> difficulties
) {
}
