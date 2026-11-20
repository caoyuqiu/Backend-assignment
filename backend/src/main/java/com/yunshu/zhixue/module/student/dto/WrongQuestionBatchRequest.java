package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class WrongQuestionBatchRequest {

    @NotBlank(message = "请选择批量操作")
    private String action;

    @NotEmpty(message = "请选择错题")
    private List<Long> wrongQuestionIds;
}
