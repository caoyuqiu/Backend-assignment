package com.yunshu.zhixue.module.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.admin.entity.StudentLearningEvent;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface StudentLearningEventMapper extends BaseMapper<StudentLearningEvent> {

    /** 学习天数：按 Asia/Shanghai 自然日去重（UTC + 8 小时）。 */
    @Select("SELECT COUNT(DISTINCT DATE(DATE_ADD(occurred_at, INTERVAL 8 HOUR))) "
            + "FROM student_learning_events WHERE student_id = #{studentId}")
    Long countLearningDaysByStudent(@Param("studentId") Long studentId);
}
