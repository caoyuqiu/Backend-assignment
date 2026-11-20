package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class RouteCoursesRequest {

    @NotNull(message = "course_ids 不能为空")
    private List<Long> courseIds;
}
