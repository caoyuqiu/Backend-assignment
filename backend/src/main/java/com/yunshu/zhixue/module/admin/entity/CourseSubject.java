package com.yunshu.zhixue.module.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 课程与学科多对多关联（对应 course_subjects 表）。
 */
@Data
@TableName("course_subjects")
public class CourseSubject {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long courseId;
    private Long subjectId;
    private Integer sortOrder;
    private LocalDateTime createdAt;
}
