package com.yunshu.zhixue.module.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.admin.entity.InterviewSession;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

public interface InterviewSessionMapper extends BaseMapper<InterviewSession> {

    @Select("SELECT COUNT(*) FROM interview_sessions WHERE student_id = #{studentId} AND status = 'completed'")
    Long countCompletedByStudent(@Param("studentId") Long studentId);

    @Select("SELECT COUNT(*) FROM interview_sessions WHERE student_id = #{studentId} AND quota_date = #{quotaDate}")
    Long countByStudentAndQuotaDate(@Param("studentId") Long studentId,
                                    @Param("quotaDate") LocalDate quotaDate);
}
