package com.yunshu.zhixue.module.admin.vo;

import java.util.List;

public record StudentDetailVO(
        StudentInfoVO student,
        StudentStatsVO stats,
        List<PracticeSessionBriefVO> recentPracticeSessions,
        List<PracticedQuestionBriefVO> recentPracticedQuestions,
        List<InterviewSessionBriefVO> recentInterviewSessions,
        List<FootprintBriefVO> recentFootprints
) {
}
