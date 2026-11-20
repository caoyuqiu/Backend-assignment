package com.yunshu.zhixue.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class CourseRequest {

    /** 多学科；至少一个，第一个作为主学科。 */
    private List<Long> subjectIds;

    /** 兼容旧调用：subjectIds 为空时使用单个学科。 */
    private Long subjectId;

    @NotBlank(message = "请输入课程标题")
    @Size(max = 200, message = "课程标题最长 200 个字符")
    private String title;

    @NotBlank(message = "请输入 B 站链接")
    @Size(max = 500, message = "链接最长 500 个字符")
    private String bilibiliUrl;

    @Size(max = 100, message = "UP 主最长 100 个字符")
    private String upName;

    @Size(max = 50, message = "时长最长 50 个字符")
    private String durationText;

    @Size(max = 500, message = "封面地址最长 500 个字符")
    private String coverUrl;

    private String description;
}
