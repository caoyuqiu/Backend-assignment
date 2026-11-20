package com.yunshu.zhixue.module.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.student.entity.StudentPageView;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

public interface StudentPageViewMapper extends BaseMapper<StudentPageView> {

    @Select("SELECT COUNT(*) FROM student_page_views WHERE viewed_at >= #{from} AND viewed_at < #{to}")
    Long countInRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
