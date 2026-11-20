package com.yunshu.zhixue.module.admin.vo;

/**
 * 申诉详情中的学员信息（手机号脱敏）。
 */
public record AppealStudentVO(
        String id,
        String nickname,
        String phoneMasked
) {
}
