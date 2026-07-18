package com.wyvern.station.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 功能说明：通用异常枚举，定义与业务无关的基础错误码
 * <p>错误码区间：{@code COMMON.4xx}、{@code COMMON.5xx}</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
public enum CommonExceptionEnum implements ExceptionDefinition {

    /**
     * 请求未经网关转发，缺少必要用户头
     */
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "COMMON.401",
            "Unauthorized: request must be forwarded through the gateway",
            "未授权：请求未经网关转发"),

    /**
     * 参数错误或请求格式不合法
     */
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "COMMON.400",
            "Bad request",
            "请求参数错误或格式不合法"),

    /**
     * 资源不存在
     */
    NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON.404",
            "Resource not found",
            "资源不存在"),

    /**
     * 服务内部错误
     */
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON.500",
            "Internal server error",
            "服务内部错误"),

    /**
     * 无权限访问目标资源
     */
    FORBIDDEN(HttpStatus.FORBIDDEN, "COMMON.403",
            "Forbidden: you do not have permission to access this resource",
            "无权限访问该资源"),

    /**
     * K3s 未连接：服务以离线模式运行，K8s 操作不可用
     */
    K8S_NOT_CONNECTED(HttpStatus.SERVICE_UNAVAILABLE, "COMMON.503",
            "K8s service is not connected, please configure K3s connection in system settings",
            "K3s 未连接，请在系统设置中配置 K3s 连接参数");

    /** HTTP status code. */
    private final HttpStatus httpStatus;

    /** Error code in MODULE.NNNN format. */
    private final String errorCode;

    /** English error message. */
    private final String errorMessage;

    /** Chinese error message. */
    private final String errorMessageZn;

    CommonExceptionEnum(HttpStatus httpStatus, String errorCode, String errorMessage, String errorMessageZn) {
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.errorMessageZn = errorMessageZn;
    }

    /**
     * 功能说明：获取对应的 HTTP 状态码
     *
     * @return HTTP 状态
     */
    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    @Override
    public String getErrorCode() {
        return errorCode;
    }

    @Override
    public String getErrorMessage() {
        return errorMessage;
    }

    @Override
    public String getErrorMessageZn() {
        return errorMessageZn;
    }
}
