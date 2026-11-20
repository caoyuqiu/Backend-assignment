package com.yunshu.zhixue.module.admin.dto;

import lombok.Data;

import java.util.List;

/**
 * 学员脱敏导出请求。
 */
@Data
public class StudentExportRequest {

    private Filters filters;

    private List<String> fieldScope;

    @Data
    public static class Filters {
        private String keyword;
        private String status;
    }
}
