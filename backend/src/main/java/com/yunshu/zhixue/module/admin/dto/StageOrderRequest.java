package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class StageOrderRequest {

    @NotEmpty(message = "stage_ids 不能为空")
    private List<Long> stageIds;
}
