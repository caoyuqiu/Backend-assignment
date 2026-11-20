package com.yunshu.zhixue.common.captcha;

/**
 * 图形验证码响应。imageBase64 为可直接用于 img src 的 data URI。
 */
public record CaptchaVO(
        String captchaId,
        String imageBase64,
        int expiresIn
) {
}
