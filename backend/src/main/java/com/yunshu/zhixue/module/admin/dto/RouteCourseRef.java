package com.yunshu.zhixue.module.admin.dto;

import lombok.Data;

/**
 * 路线课程引用及所属路线学科，用于课程学科变更后的清理判断。
 */
@Data
public class RouteCourseRef {

    private Long id;
    private Long subjectId;
}
