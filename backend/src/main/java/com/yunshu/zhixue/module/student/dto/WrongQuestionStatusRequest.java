package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class WrongQuestionStatusRequest {

    @NotBlank(message = "请选择操作状态")
    private String status;
}
