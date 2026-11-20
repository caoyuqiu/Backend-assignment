package com.yunshu.zhixue.module.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.admin.entity.CourseLearningRecord;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CourseLearningRecordMapper extends BaseMapper<CourseLearningRecord> {

    @Select("SELECT COUNT(*) FROM course_learning_records WHERE student_id = #{studentId} AND is_learned = 1")
    Long countLearnedByStudent(@Param("studentId") Long studentId);
}
