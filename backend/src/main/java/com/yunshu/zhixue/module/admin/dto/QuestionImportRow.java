package com.yunshu.zhixue.module.admin.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 刷题题目导入行（固定 17 列）。
 */
@Data
public class QuestionImportRow {

    @ExcelProperty(index = 0)
    private String questionType;

    @ExcelProperty(index = 1)
    private String subjectName;

    @ExcelProperty(index = 2)
    private String stageName;

    @ExcelProperty(index = 3)
    private String difficulty;

    @ExcelProperty(index = 4)
    private String dimensionName;

    @ExcelProperty(index = 5)
    private String stem;

    @ExcelProperty(index = 6)
    private String optionA;

    @ExcelProperty(index = 7)
    private String optionB;

    @ExcelProperty(index = 8)
    private String optionC;

    @ExcelProperty(index = 9)
    private String optionD;

    @ExcelProperty(index = 10)
    private String optionE;

    @ExcelProperty(index = 11)
    private String optionF;

    @ExcelProperty(index = 12)
    private String correctAnswer;

    @ExcelProperty(index = 13)
    private String analysis;

    @ExcelProperty(index = 14)
    private String referenceAnswer;

    @ExcelProperty(index = 15)
    private String scoringPoints;

    @ExcelProperty(index = 16)
    private String passRatio;
}
