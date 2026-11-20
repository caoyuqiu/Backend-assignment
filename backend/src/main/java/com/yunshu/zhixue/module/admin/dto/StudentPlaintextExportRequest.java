package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 学员明文导出申请。
 */
@Data
public class StudentPlaintextExportRequest {

    private StudentExportRequest.Filters filters;

    @NotBlank(message = "请填写导出用途")
    @Size(max = 500, message = "导出用途不能超过 500 字")
    private String purpose;

    private List<String> fieldScope;
}
