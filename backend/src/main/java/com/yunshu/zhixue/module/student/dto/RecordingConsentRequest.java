package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RecordingConsentRequest {

    @NotBlank(message = "请选择录音授权状态")
    private String status;
}
