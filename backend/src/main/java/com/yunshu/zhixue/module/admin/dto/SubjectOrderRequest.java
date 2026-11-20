package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class SubjectOrderRequest {

    @NotEmpty(message = "subject_ids 不能为空")
    private List<Long> subjectIds;
}
