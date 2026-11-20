package com.yunshu.zhixue.common.api;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一响应包裹，与《04.API接口设计.md》3.5 节一致。
 *
 * <p>成功：{@code code = "OK"}；失败：{@code code} 为稳定业务错误码。
 * {@code data} 无数据时为 {@code null}，{@code details} 为字段级错误/冲突对象等可选信息。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResult<T> {

    private String code;
    private String message;
    private T data;
    private String requestId;
    private Object details;

    public static <T> ApiResult<T> ok(T data) {
        return new ApiResult<>("OK", "success", data, null, null);
    }

    public static <T> ApiResult<T> ok() {
        return ok(null);
    }

    public static <T> ApiResult<T> error(String code, String message) {
        return new ApiResult<>(code, message, null, null, null);
    }

    public static <T> ApiResult<T> error(String code, String message, Object details) {
        return new ApiResult<>(code, message, null, null, details);
    }

    public ApiResult<T> withRequestId(String requestId) {
        this.requestId = requestId;
        return this;
    }
}
