package com.yunshu.zhixue.module.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.student.entity.StudentPracticedQuestion;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface StudentPracticedQuestionMapper extends BaseMapper<StudentPracticedQuestion> {

    @Delete("DELETE spq FROM student_practiced_questions spq "
            + "JOIN questions q ON q.id = spq.question_id "
            + "WHERE spq.student_id = #{studentId} AND q.stage_id = #{stageId}")
    int deleteByStudentAndStage(@Param("studentId") Long studentId,
                                @Param("stageId") Long stageId);

    @Select("SELECT COUNT(*) FROM student_practiced_questions WHERE student_id = #{studentId}")
    Long countByStudent(@Param("studentId") Long studentId);

    @Select("SELECT COUNT(*) FROM student_practiced_questions spq "
            + "JOIN questions q ON q.id = spq.question_id "
            + "WHERE spq.student_id = #{studentId} AND q.stage_id = #{stageId}")
    Long countByStudentAndStage(@Param("studentId") Long studentId,
                                @Param("stageId") Long stageId);
}
