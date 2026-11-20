package com.yunshu.zhixue.module.admin.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * A02 数据看板聚合查询。
 */
public interface DashboardMapper {

    @Select("SELECT COUNT(*) FROM students WHERE created_at >= #{from} AND created_at < #{to}")
    Long countRegistrations(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("WITH activity AS ("
            + "SELECT student_id, logged_in_at AS activity_at FROM student_login_logs "
            + "WHERE logged_in_at >= #{from} AND logged_in_at < #{to} "
            + "UNION ALL SELECT student_id, occurred_at FROM student_learning_events "
            + "WHERE occurred_at >= #{from} AND occurred_at < #{to} "
            + "UNION ALL SELECT student_id, clicked_at FROM learning_footprints "
            + "WHERE clicked_at >= #{from} AND clicked_at < #{to} "
            + "UNION ALL SELECT student_id, viewed_at FROM student_page_views "
            + "WHERE student_id IS NOT NULL AND viewed_at >= #{from} AND viewed_at < #{to} "
            + "UNION ALL SELECT student_id, completed_at FROM practice_sessions "
            + "WHERE completed_at >= #{from} AND completed_at < #{to} "
            + "UNION ALL SELECT student_id, started_at FROM interview_sessions "
            + "WHERE started_at >= #{from} AND started_at < #{to}) "
            + "SELECT COUNT(DISTINCT student_id) FROM activity")
    Long countDau(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("WITH reg AS ("
            + "SELECT id, DATE(DATE_ADD(created_at, INTERVAL 8 HOUR)) AS reg_date FROM students "
            + "WHERE created_at >= #{from} AND created_at < #{to}), "
            + "activity AS ("
            + "SELECT student_id, logged_in_at AS activity_at FROM student_login_logs "
            + "WHERE logged_in_at >= #{from} "
            + "UNION ALL SELECT student_id, occurred_at FROM student_learning_events WHERE occurred_at >= #{from} "
            + "UNION ALL SELECT student_id, clicked_at FROM learning_footprints WHERE clicked_at >= #{from} "
            + "UNION ALL SELECT student_id, viewed_at FROM student_page_views "
            + "WHERE student_id IS NOT NULL AND viewed_at >= #{from}) "
            + "SELECT COUNT(*) AS registration_count, "
            + "COALESCE(SUM(CASE WHEN EXISTS (SELECT 1 FROM activity a WHERE a.student_id = reg.id "
            + "AND DATE(DATE_ADD(a.activity_at, INTERVAL 8 HOUR)) = DATE_ADD(reg.reg_date, INTERVAL 1 DAY)) "
            + "THEN 1 ELSE 0 END), 0) AS next_day_count, "
            + "COALESCE(SUM(CASE WHEN EXISTS (SELECT 1 FROM activity a WHERE a.student_id = reg.id "
            + "AND DATE(DATE_ADD(a.activity_at, INTERVAL 8 HOUR)) = DATE_ADD(reg.reg_date, INTERVAL 7 DAY)) "
            + "THEN 1 ELSE 0 END), 0) AS seven_day_count "
            + "FROM reg")
    Map<String, Object> selectRetention(@Param("from") LocalDateTime from,
                                        @Param("to") LocalDateTime to);

    @Select("SELECT COUNT(*) FROM student_page_views WHERE viewed_at >= #{from} AND viewed_at < #{to}")
    Long countPageViews(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("SELECT COUNT(*) FROM course_learning_records "
            + "WHERE is_learned = 1 AND learned_at >= #{from} AND learned_at < #{to}")
    Long countLearnedMarks(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("SELECT COUNT(DISTINCT course_id) FROM course_learning_records "
            + "WHERE is_learned = 1 AND learned_at >= #{from} AND learned_at < #{to}")
    Long countDistinctLearnedCourses(@Param("from") LocalDateTime from,
                                     @Param("to") LocalDateTime to);

    @Select("SELECT COUNT(*) AS answered_count, COALESCE(SUM(is_correct), 0) AS correct_count "
            + "FROM student_practice_attempts "
            + "WHERE grading_status = 'graded' AND answered_at >= #{from} AND answered_at < #{to}")
    Map<String, Object> selectPracticeAggregate(@Param("from") LocalDateTime from,
                                                @Param("to") LocalDateTime to);

    @Select("SELECT st.subject_id AS subject_id, s.name AS subject_name, COUNT(*) AS wrong_count "
            + "FROM student_practice_attempts a "
            + "JOIN questions q ON q.id = a.question_id "
            + "JOIN stages st ON st.id = q.stage_id "
            + "JOIN subjects s ON s.id = st.subject_id "
            + "WHERE a.grading_status = 'graded' AND a.is_correct = 0 "
            + "AND a.answered_at >= #{from} AND a.answered_at < #{to} "
            + "GROUP BY st.subject_id, s.name ORDER BY wrong_count DESC")
    List<Map<String, Object>> selectWrongBySubject(@Param("from") LocalDateTime from,
                                                   @Param("to") LocalDateTime to);

    @Select("SELECT q.dimension_id AS dimension_id, d.name AS dimension_name, COUNT(*) AS wrong_count "
            + "FROM student_practice_attempts a "
            + "JOIN questions q ON q.id = a.question_id "
            + "JOIN ability_dimensions d ON d.id = q.dimension_id "
            + "WHERE a.grading_status = 'graded' AND a.is_correct = 0 "
            + "AND a.answered_at >= #{from} AND a.answered_at < #{to} "
            + "GROUP BY q.dimension_id, d.name ORDER BY wrong_count DESC")
    List<Map<String, Object>> selectWrongByDimension(@Param("from") LocalDateTime from,
                                                      @Param("to") LocalDateTime to);

    @Select("SELECT COUNT(*) AS completed_count, COALESCE(AVG(total_score), 0) AS average_score "
            + "FROM interview_sessions "
            + "WHERE status = 'completed' AND ended_at >= #{from} AND ended_at < #{to}")
    Map<String, Object> selectInterviewAggregate(@Param("from") LocalDateTime from,
                                                 @Param("to") LocalDateTime to);

    @Select("SELECT d.id AS dimension_id, d.name AS dimension_name, "
            + "AVG(rd.score) AS average_score, COUNT(*) AS assessed_count "
            + "FROM interview_sessions i "
            + "JOIN interview_reports r ON r.interview_session_id = i.id "
            + "JOIN interview_report_dimensions rd ON rd.report_id = r.id "
            + "JOIN ability_dimensions d ON d.id = rd.dimension_id "
            + "WHERE i.status = 'completed' AND i.ended_at >= #{from} AND i.ended_at < #{to} "
            + "GROUP BY d.id, d.name, d.sort_order ORDER BY d.sort_order")
    List<Map<String, Object>> selectInterviewDimensionAverages(
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("SELECT DATE(DATE_ADD(viewed_at, INTERVAL 8 HOUR)) AS date, COUNT(*) AS value "
            + "FROM student_page_views WHERE viewed_at >= #{from} AND viewed_at < #{to} "
            + "GROUP BY DATE(DATE_ADD(viewed_at, INTERVAL 8 HOUR))")
    List<Map<String, Object>> selectVisitTrend(@Param("from") LocalDateTime from,
                                               @Param("to") LocalDateTime to);

    @Select("SELECT DATE(DATE_ADD(created_at, INTERVAL 8 HOUR)) AS date, COUNT(*) AS value "
            + "FROM students WHERE created_at >= #{from} AND created_at < #{to} "
            + "GROUP BY DATE(DATE_ADD(created_at, INTERVAL 8 HOUR))")
    List<Map<String, Object>> selectRegistrationTrend(@Param("from") LocalDateTime from,
                                                      @Param("to") LocalDateTime to);

    @Select("SELECT DATE(DATE_ADD(answered_at, INTERVAL 8 HOUR)) AS date, COUNT(*) AS value "
            + "FROM student_practice_attempts "
            + "WHERE grading_status = 'graded' AND answered_at >= #{from} AND answered_at < #{to} "
            + "GROUP BY DATE(DATE_ADD(answered_at, INTERVAL 8 HOUR))")
    List<Map<String, Object>> selectPracticeTrend(@Param("from") LocalDateTime from,
                                                  @Param("to") LocalDateTime to);

    @Select("SELECT DATE(DATE_ADD(ended_at, INTERVAL 8 HOUR)) AS date, COUNT(*) AS value "
            + "FROM interview_sessions "
            + "WHERE status = 'completed' AND ended_at >= #{from} AND ended_at < #{to} "
            + "GROUP BY DATE(DATE_ADD(ended_at, INTERVAL 8 HOUR))")
    List<Map<String, Object>> selectInterviewTrend(@Param("from") LocalDateTime from,
                                                   @Param("to") LocalDateTime to);

    @Select("SELECT subject_id, subject_name, COUNT(DISTINCT student_id) AS student_count FROM ("
            + "SELECT a.student_id AS student_id, st.subject_id AS subject_id, s.name AS subject_name "
            + "FROM student_practice_attempts a JOIN questions q ON q.id = a.question_id "
            + "JOIN stages st ON st.id = q.stage_id JOIN subjects s ON s.id = st.subject_id "
            + "WHERE a.grading_status = 'graded' AND a.answered_at >= #{from} "
            + "UNION "
            + "SELECT lf.student_id, cs.subject_id, s.name FROM learning_footprints lf "
            + "JOIN courses c ON c.id = lf.course_id "
            + "JOIN course_subjects cs ON cs.course_id = c.id "
            + "JOIN subjects s ON s.id = cs.subject_id "
            + "WHERE lf.clicked_at >= #{from} AND c.deleted_at IS NULL"
            + ") t GROUP BY subject_id, subject_name ORDER BY student_count DESC")
    List<Map<String, Object>> selectStudentDistribution(@Param("from") LocalDateTime from);

    @Select("SELECT COUNT(DISTINCT student_id) FROM ("
            + "SELECT a.student_id AS student_id, st.subject_id AS subject_id "
            + "FROM student_practice_attempts a JOIN questions q ON q.id = a.question_id "
            + "JOIN stages st ON st.id = q.stage_id "
            + "WHERE a.grading_status = 'graded' AND a.answered_at >= #{from} "
            + "UNION "
            + "SELECT lf.student_id, cs.subject_id FROM learning_footprints lf "
            + "JOIN courses c ON c.id = lf.course_id "
            + "JOIN course_subjects cs ON cs.course_id = c.id "
            + "WHERE lf.clicked_at >= #{from} AND c.deleted_at IS NULL"
            + ") t")
    Long countActiveStudents(@Param("from") LocalDateTime from);
}
