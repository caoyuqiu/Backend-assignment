package com.yunshu.zhixue.module.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.student.entity.StudentPracticeAttempt;
import com.yunshu.zhixue.module.student.vo.AbilityPracticeScoreRow;
import com.yunshu.zhixue.module.student.vo.HotStageRow;
import com.yunshu.zhixue.module.student.vo.PracticeTrendRow;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

public interface StudentPracticeAttemptMapper extends BaseMapper<StudentPracticeAttempt> {

    @Select("SELECT dimension_id AS dimensionId, COUNT(*) AS answeredCount, "
            + "AVG(CASE WHEN full_score > 0 THEN score * 100.0 / full_score ELSE 0 END) AS score "
            + "FROM student_practice_attempts "
            + "WHERE student_id = #{studentId} AND grading_status = 'graded' "
            + "GROUP BY dimension_id")
    List<AbilityPracticeScoreRow> selectDimensionScores(@Param("studentId") Long studentId);

    @Select("SELECT COUNT(*) FROM student_practice_attempts "
            + "WHERE student_id = #{studentId} AND grading_status = 'graded'")
    Long countAnsweredByStudent(@Param("studentId") Long studentId);

    @Select("SELECT DATE(DATE_ADD(answered_at, INTERVAL 8 HOUR)) AS date, "
            + "COUNT(*) AS answered_count, SUM(is_correct) AS correct_count "
            + "FROM student_practice_attempts "
            + "WHERE student_id = #{studentId} AND grading_status = 'graded' "
            + "AND answered_at >= #{from} "
            + "GROUP BY DATE(DATE_ADD(answered_at, INTERVAL 8 HOUR))")
    List<PracticeTrendRow> selectDailyTrend(@Param("studentId") Long studentId,
                                            @Param("from") LocalDateTime from);

    @Select("SELECT q.stage_id AS stage_id, COUNT(DISTINCT a.student_id) AS student_count "
            + "FROM student_practice_attempts a JOIN questions q ON q.id = a.question_id "
            + "WHERE a.grading_status = 'graded' AND a.answered_at >= #{from} "
            + "GROUP BY q.stage_id ORDER BY student_count DESC LIMIT 6")
    List<HotStageRow> selectHotStages(@Param("from") LocalDateTime from);
}
