package com.yunshu.zhixue.module.student.vo;

import com.yunshu.zhixue.module.publicapi.vo.SubjectVO;

public record LearningSubjectOverviewVO(
        SubjectVO subject,
        long routeCount,
        long courseCount,
        long learnedCourseCount,
        int progressPercent
) {
}
