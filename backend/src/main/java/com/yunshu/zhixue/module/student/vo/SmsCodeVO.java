package com.yunshu.zhixue.module.student.vo;

public record SmsCodeVO(
        int expiresIn,
        int nextSendAfter
) {
}
