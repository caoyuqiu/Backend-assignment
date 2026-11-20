package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 学习路线与课程的关联（对应 route_courses 表）。
 */
@Data
@TableName("route_courses")
public class RouteCourse {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long routeId;
    private Long courseId;
    private Integer sortOrder;
}
