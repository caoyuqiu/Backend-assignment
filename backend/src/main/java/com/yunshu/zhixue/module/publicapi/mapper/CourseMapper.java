package com.yunshu.zhixue.module.publicapi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.publicapi.entity.Course;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;

public interface CourseMapper extends BaseMapper<Course> {

    /** 清理指向该课程的维度映射。 */
    @Delete("DELETE FROM dimension_mappings WHERE target_type = 'course' AND target_id = #{courseId}")
    int deleteDimensionMappings(@Param("courseId") Long courseId);
}
