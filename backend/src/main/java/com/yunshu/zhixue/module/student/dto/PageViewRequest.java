package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PageViewRequest {

    @NotBlank(message = "page_path 不能为空")
    @Size(max = 255, message = "page_path 过长")
    private String pagePath;

    @Size(max = 100, message = "page_title 过长")
    private String pageTitle;

    @Size(max = 500, message = "referrer 过长")
    private String referrer;

    @Size(max = 64, message = "visitor_key 过长")
    private String visitorKey;
}
