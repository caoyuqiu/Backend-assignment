package com.yunshu.zhixue.common.trace;

import com.yunshu.zhixue.common.api.ApiResult;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * 为所有 {@link ApiResult} 成功响应自动补全 request_id，保证与契约一致。
 * 错误响应已由 {@code GlobalExceptionHandler} 设置，此处不覆盖。
 */
@RestControllerAdvice
public class RequestIdResponseAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof ApiResult<?> apiResult && apiResult.getRequestId() == null) {
            apiResult.setRequestId(RequestContext.getRequestId());
        }
        return body;
    }
}
