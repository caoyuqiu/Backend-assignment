package com.yunshu.zhixue.module.student.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 学员题库统计查询。
 */
public interface StudentQuestionBankMapper {

    @Select("SELECT COUNT(*) FROM student_practiced_questions spq "
            + "JOIN questions q ON q.id = spq.question_id "
            + "JOIN stages s ON s.id = q.stage_id "
            + "WHERE spq.student_id = #{studentId} AND s.subject_id = #{subjectId} "
            + "AND q.status = 'published'")
    Long countPracticedBySubject(@Param("studentId") Long studentId,
                                 @Param("subjectId") Long subjectId);

    @Select("SELECT COUNT(*) FROM student_practiced_questions spq "
            + "JOIN questions q ON q.id = spq.question_id "
            + "WHERE spq.student_id = #{studentId} AND q.stage_id = #{stageId} "
            + "AND q.status = 'published'")
    Long countPracticedByStage(@Param("studentId") Long studentId,
                               @Param("stageId") Long stageId);
}
