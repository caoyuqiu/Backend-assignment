package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ExportApprovalRequest {

    @NotBlank(message = "请选择审批结果")
    private String decision;

    private String comment;
}
