package com.wyvern.station.common.exception;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.http.HttpStatus;

/**
 * 功能说明：业务层抛出的受控异常，携带 HTTP 状态码与结构化错误信息
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class HttpMessageException extends RuntimeException {

    /**
     * HTTP 状态码
     */
    private final int httpStatusCode;

    /**
     * 业务错误码，格式为 {@code MODULE.NNNN}
     */
    private final String errorCode;

    /**
     * 英文错误描述
     */
    private final String message;

    /**
     * 补充错误详情，可为 {@code null}
     */
    private final String details;

    /**
     * 功能说明：使用 HTTP 状态与异常定义构造异常
     *
     * @param httpStatus          HTTP 状态
     * @param exceptionDefinition 业务异常定义
     */
    public HttpMessageException(HttpStatus httpStatus, ExceptionDefinition exceptionDefinition) {
        this.httpStatusCode = httpStatus.value();
        this.errorCode = exceptionDefinition.getErrorCode();
        this.message = exceptionDefinition.getErrorMessage();
        this.details = exceptionDefinition.getErrorDetails();
    }

    /**
     * 功能说明：使用 HTTP 状态、异常定义和自定义详情构造异常
     *
     * @param httpStatus          HTTP 状态
     * @param exceptionDefinition 业务异常定义
     * @param details             额外补充详情
     */
    public HttpMessageException(HttpStatus httpStatus, ExceptionDefinition exceptionDefinition, String details) {
        this.httpStatusCode = httpStatus.value();
        this.errorCode = exceptionDefinition.getErrorCode();
        this.message = exceptionDefinition.getErrorMessage();
        this.details = details;
    }
}
