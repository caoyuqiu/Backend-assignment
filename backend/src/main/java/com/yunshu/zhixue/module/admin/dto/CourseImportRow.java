package com.yunshu.zhixue.module.admin.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 课程导入 Excel 行（固定 6 列）。
 */
@Data
public class CourseImportRow {

    @ExcelProperty(index = 0)
    private String title;

    @ExcelProperty(index = 1)
    private String subjectName;

    @ExcelProperty(index = 2)
    private String bilibiliUrl;

    @ExcelProperty(index = 3)
    private String upName;

    @ExcelProperty(index = 4)
    private String durationText;

    @ExcelProperty(index = 5)
    private String coverUrl;
}
