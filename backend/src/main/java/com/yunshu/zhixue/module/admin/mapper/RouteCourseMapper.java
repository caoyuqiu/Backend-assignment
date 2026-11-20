package com.yunshu.zhixue.module.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.module.admin.dto.RouteCourseRef;
import com.yunshu.zhixue.module.admin.entity.RouteCourse;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface RouteCourseMapper extends BaseMapper<RouteCourse> {

    /** 未删除路线对该课程的引用数。 */
    @Select("SELECT COUNT(*) FROM route_courses rc JOIN learning_routes lr ON rc.route_id = lr.id "
            + "WHERE rc.course_id = #{courseId} AND lr.deleted_at IS NULL")
    Long countActiveReferences(@Param("courseId") Long courseId);

    /** 未删除路线对该课程的引用及其路线所属学科。 */
    @Select("SELECT rc.id AS id, lr.subject_id AS subject_id "
            + "FROM route_courses rc JOIN learning_routes lr ON rc.route_id = lr.id "
            + "WHERE rc.course_id = #{courseId} AND lr.deleted_at IS NULL")
    List<RouteCourseRef> findActiveRouteCourses(@Param("courseId") Long courseId);

    /** 路线下未删除课程数。 */
    @Select("SELECT COUNT(*) FROM route_courses rc JOIN courses c ON rc.course_id = c.id "
            + "WHERE rc.route_id = #{routeId} AND c.deleted_at IS NULL")
    Long countActiveCourses(@Param("routeId") Long routeId);
}
