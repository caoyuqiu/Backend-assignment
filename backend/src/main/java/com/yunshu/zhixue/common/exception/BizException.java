package com.yunshu.zhixue.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 业务异常。抛出后由 {@link GlobalExceptionHandler} 转为统一错误响应。
 */
@Getter
public class BizException extends RuntimeException {

    private final String code;
    private final HttpStatus status;
    private final Object details;

    public BizException(ErrorCode errorCode) {
        this(errorCode, errorCode.getDefaultMessage(), null);
    }

    public BizException(ErrorCode errorCode, String message) {
        this(errorCode, message, null);
    }

    public BizException(ErrorCode errorCode, String message, Object details) {
        super(message);
        this.code = errorCode.getCode();
        this.status = errorCode.getStatus();
        this.details = details;
    }

    /** 自定义错误码与 HTTP 状态（用于未预置在枚举中的业务码）。 */
    public BizException(String code, HttpStatus status, String message, Object details) {
        super(message);
        this.code = code;
        this.status = status;
        this.details = details;
    }
}
