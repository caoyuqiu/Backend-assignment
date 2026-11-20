package com.yunshu.zhixue.module.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.admin.entity.ShortAnswerGrading;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

public interface ShortAnswerGradingMapper extends BaseMapper<ShortAnswerGrading> {

    @Select("SELECT COUNT(*) FROM short_answer_gradings "
            + "WHERE student_id = #{studentId} AND quota_date = #{quotaDate} "
            + "AND quota_consumed = 1 AND grading_status = 'graded'")
    Long countQuotaUsed(@Param("studentId") Long studentId,
                        @Param("quotaDate") LocalDate quotaDate);
}
