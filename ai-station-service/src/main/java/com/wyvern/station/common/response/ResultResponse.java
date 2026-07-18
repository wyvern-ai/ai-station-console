package com.wyvern.station.common.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.ResponseEntity;

/**
 * 功能说明：统一响应工具类，提供静态工厂方法构建标准 HTTP 响应
 * <p>成功路径直接返回业务数据（裸数据，无外层包装），
 * 失败路径返回包含 {@link ErrorResponse} 的结构体；
 * 失败通常由 {@link com.wyvern.station.common.exception.GlobalExceptionHandler} 自动处理</p>
 *
 * @param <T> 响应体中业务数据的类型
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResultResponse<T> {

    /**
     * 异常响应体，仅在发生错误时出现
     */
    @Schema(description = "异常响应体，仅在发生错误时出现")
    private ErrorResponse error;

    /**
     * 功能说明：构建 HTTP 200 成功响应，响应体直接为业务数据
     *
     * @param <T>  响应体类型
     * @param data 业务数据，可为 {@code null}
     * @return HTTP 200 ResponseEntity
     */
    public static <T> ResponseEntity<T> success(T data) {
        return ResponseEntity.ok(data);
    }

    /**
     * 功能说明：构建指定状态码的成功响应
     *
     * @param <T>            响应体类型
     * @param httpStatusCode HTTP 状态码，例如 201、204
     * @param data           响应体，无返回时传 {@code null}
     * @return 指定状态码的 ResponseEntity
     */
    public static <T> ResponseEntity<T> success(int httpStatusCode, T data) {
        return ResponseEntity.status(httpStatusCode).body(data);
    }

    /**
     * 功能说明：构建失败响应（不含 details）
     *
     * @param <T>            占位泛型
     * @param httpStatusCode HTTP 状态码，例如 400、404
     * @param errorCode      业务错误码，例如 {@code "APP.1101"}
     * @param message        错误描述
     * @return 包含 {@link ErrorResponse} 的 ResponseEntity
     */
    public static <T> ResponseEntity<ResultResponse<T>> error(int httpStatusCode, String errorCode, String message) {
        ResultResponse<T> result = new ResultResponse<>();
        ErrorResponse err = new ErrorResponse();
        err.setCode(errorCode);
        err.setMessage(message);
        result.setError(err);
        return ResponseEntity.status(httpStatusCode).body(result);
    }

    /**
     * 功能说明：构建失败响应（含 details）
     *
     * @param <T>            占位泛型
     * @param httpStatusCode HTTP 状态码
     * @param errorCode      业务错误码
     * @param message        错误描述
     * @param details        补充详情
     * @return 包含 {@link ErrorResponse} 的 ResponseEntity
     */
    public static <T> ResponseEntity<ResultResponse<T>> error(int httpStatusCode, String errorCode,
                                                               String message, String details) {
        ResultResponse<T> result = new ResultResponse<>();
        ErrorResponse err = new ErrorResponse();
        err.setCode(errorCode);
        err.setMessage(message);
        err.setDetails(details);
        result.setError(err);
        return ResponseEntity.status(httpStatusCode).body(result);
    }

    /**
     * 错误响应体，仅在发生异常时出现在响应中
     */
    @Data
    public static class ErrorResponse {

        /**
         * 错误码，格式为 {@code MODULE.NNNN}
         */
        @Schema(description = "错误码", example = "APP.1101")
        private String code;

        /**
         * 错误信息
         */
        @Schema(description = "错误信息", example = "Application not found")
        private String message;

        /**
         * 详细信息
         */
        @Schema(description = "详细信息")
        private String details;
    }
}
