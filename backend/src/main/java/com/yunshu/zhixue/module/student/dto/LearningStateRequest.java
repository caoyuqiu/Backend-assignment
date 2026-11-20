package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class LearningStateRequest {

    @NotNull(message = "请选择是否已学")
    private Boolean isLearned;
}
