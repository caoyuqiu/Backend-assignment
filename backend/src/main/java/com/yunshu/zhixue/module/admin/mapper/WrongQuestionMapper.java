package com.yunshu.zhixue.module.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.module.admin.entity.WrongQuestion;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface WrongQuestionMapper extends BaseMapper<WrongQuestion> {

    @Select("SELECT COUNT(*) FROM wrong_questions WHERE student_id = #{studentId} AND status = 'pending_review'")
    Long countPendingByStudent(@Param("studentId") Long studentId);

    @Select("<script>"
            + "SELECT wq.* FROM wrong_questions wq "
            + "LEFT JOIN questions q ON q.id = wq.question_id "
            + "LEFT JOIN stages st ON st.id = q.stage_id "
            + "WHERE wq.student_id = #{studentId} AND wq.status = #{status} "
            + "<if test='subjectId != null'>AND st.subject_id = #{subjectId} </if>"
            + "<if test='dimensionId != null'>AND q.dimension_id = #{dimensionId} </if>"
            + "<if test='errorLevel != null'>AND CASE "
            + "WHEN wq.wrong_count &gt;= 3 THEN 'heavy' "
            + "WHEN wq.wrong_count = 2 THEN 'medium' ELSE 'light' END = #{errorLevel} </if>"
            + "ORDER BY wq.last_wrong_at DESC, wq.id DESC"
            + "</script>")
    IPage<WrongQuestion> selectStudentPage(Page<WrongQuestion> page,
                                           @Param("studentId") Long studentId,
                                           @Param("status") String status,
                                           @Param("subjectId") Long subjectId,
                                           @Param("dimensionId") Long dimensionId,
                                           @Param("errorLevel") String errorLevel);
}
