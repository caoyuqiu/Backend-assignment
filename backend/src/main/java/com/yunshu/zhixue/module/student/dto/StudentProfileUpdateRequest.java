package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StudentProfileUpdateRequest {

    @NotBlank(message = "请输入昵称")
    @Size(max = 50, message = "昵称不能超过 50 字")
    private String nickname;
}
