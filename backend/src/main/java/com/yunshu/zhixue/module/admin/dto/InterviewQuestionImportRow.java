package com.yunshu.zhixue.module.admin.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 面试题导入行（固定 5 列）。
 */
@Data
public class InterviewQuestionImportRow {

    @ExcelProperty(index = 0)
    private String subjectName;

    @ExcelProperty(index = 1)
    private String difficulty;

    @ExcelProperty(index = 2)
    private String dimensionName;

    @ExcelProperty(index = 3)
    private String stem;

    @ExcelProperty(index = 4)
    private String referencePoints;
}
