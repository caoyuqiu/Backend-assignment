package com.yunshu.zhixue.module.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.admin.entity.PracticeAnswer;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface PracticeAnswerMapper extends BaseMapper<PracticeAnswer> {

    @Select("SELECT pa.* FROM practice_answers pa "
            + "JOIN practice_sessions ps ON ps.id = pa.practice_session_id "
            + "WHERE ps.student_id = #{studentId} AND pa.question_id = #{questionId} "
            + "ORDER BY pa.answered_at DESC, pa.id DESC LIMIT 1")
    PracticeAnswer selectLatestByStudentAndQuestion(@Param("studentId") Long studentId,
                                                    @Param("questionId") Long questionId);
}
