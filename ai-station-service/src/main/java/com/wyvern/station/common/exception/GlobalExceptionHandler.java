package com.wyvern.station.common.exception;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 功能说明：全局异常拦截器，统一将受控与非受控异常转换为标准 JSON 错误响应
 *
 * <p>响应格式：
 * <pre>{@code
 * {
 *   "error": { "code": "APP.1101", "message": "Application not found", "details": "..." }
 * }
 * }</pre>
 * </p>
 *
 * <p>内置错误码：{@code COMMON.400/500}，{@code DATABASE.1001-1006}</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * 功能说明：处理 Jakarta Validation 参数校验失败（{@code @Valid} 触发的 BindException）
     * <p>从第一个 FieldError 的 {@code defaultMessage} 中读取错误码，
     * 通过 {@link ExceptionRegister} 查找描述；未注册则降级为通用 400 响应</p>
     *
     * @param e Spring 绑定异常
     * @return HTTP 400 响应，body 包含 {@code error} 对象
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<?> handleBindException(BindException e) {
        List<FieldError> fieldErrors = e.getBindingResult().getFieldErrors();
        if (fieldErrors.isEmpty()) {
            return customerException(400, "COMMON.400", "bad request", null);
        }
        FieldError firstError = fieldErrors.get(0);
        String errorCode = firstError.getDefaultMessage();

        ExceptionDefinition def = ExceptionRegister.getByCode(errorCode);
        if (def == null) {
            return customerException(400, "COMMON.400", "bad request", buildErrorDetails(fieldErrors));
        }
        return customerException(400, def.getErrorCode(), def.getErrorMessage(), buildErrorDetails(fieldErrors));
    }

    /**
     * 功能说明：处理 {@code @Validated} + {@code @Pattern} 等方法参数约束违反异常
     * <p>当 Controller 方法参数（如 {@code @RequestParam orderBy}）校验失败时触发</p>
     *
     * @param e 约束违反异常
     * @return HTTP 400 响应
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<?> handleConstraintViolation(ConstraintViolationException e) {
        String details = e.getConstraintViolations().stream()
                .map(cv -> {
                    String path = cv.getPropertyPath().toString();
                    String param = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : path;
                    return param + ": " + cv.getMessage();
                })
                .collect(Collectors.joining("; "));
        log.warn("Constraint violation: {}", details);
        return customerException(400, "COMMON.400", "invalid parameter", details);
    }

    /**
     * 功能说明：处理业务层主动抛出的 {@link HttpMessageException}
     *
     * @param e 业务异常
     * @return 响应，HTTP 状态码与 {@code error} 对象由异常携带的信息决定
     */
    @ExceptionHandler(HttpMessageException.class)
    public ResponseEntity<?> handleHttpMessageException(HttpMessageException e) {
        log.warn("Business exception: {}", e.getMessage());
        return customerException(e.getHttpStatusCode(), e.getErrorCode(), e.getMessage(), e.getDetails());
    }

    /**
     * 功能说明：处理数据库唯一键冲突，固定映射为错误码 {@code DATABASE.1001}
     *
     * @param e Spring Data 唯一键异常
     * @return HTTP 400 响应
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<?> handleDuplicateKeyException(DuplicateKeyException e) {
        log.warn("Duplicate key: {}", e.getMessage());
        return customerException(400, "DATABASE.1001", "Record already exists", extractDbDetails(e));
    }

    /**
     * 功能说明：处理数据完整性约束违反，根据异常消息关键字自动归类错误码
     *
     * @param e Spring Data 完整性异常
     * @return HTTP 400 响应
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> handleDataIntegrityViolation(DataIntegrityViolationException e) {
        log.warn("Data integrity violation: {}", e.getMessage());
        String msg = e.getMessage();
        String code;
        if (msg != null && (msg.contains("unique") || msg.contains("duplicate"))) {
            code = "DATABASE.1001";
        } else if (msg != null && msg.contains("foreign key")) {
            code = "DATABASE.1002";
        } else if (msg != null && msg.contains("not null")) {
            code = "DATABASE.1003";
        } else {
            code = "DATABASE.1006";
        }
        return customerException(400, code, "Data validation failed", extractDbDetails(e));
    }

    /**
     * 功能说明：处理底层 SQL 异常（连接失败、语法错误等）
     *
     * @param e SQL 异常
     * @return HTTP 400 响应，错误码 {@code DATABASE.1005}
     */
    @ExceptionHandler(SQLException.class)
    public ResponseEntity<?> handleSQLException(SQLException e) {
        log.warn("SQL exception: {}", e.getMessage());
        return customerException(400, "DATABASE.1005", "Database operation failed", extractDbDetails(e));
    }

    /**
     * 功能说明：处理 Spring {@link DataAccessException}（MyBatis 等通常将 {@link SQLException} 包装在内），
     * 避免落入通用 {@link Exception} 处理器仅返回 “internal server error”
     *
     * @param e 数据访问异常
     * @return HTTP 503，提示检查数据库与迁移
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<?> handleDataAccessException(DataAccessException e) {
        Throwable cause = e.getMostSpecificCause();
        log.warn("Data access exception: {}", cause.getMessage());
        String details = cause.getMessage() != null ? cause.getMessage() : e.getMessage();
        if (details != null && details.length() > 400) {
            details = details.substring(0, 400) + "...";
        }
        return customerException(HttpStatus.SERVICE_UNAVAILABLE.value(), "DATABASE.503",
                "数据库访问失败，请检查数据库连接与 Flyway 迁移是否已执行", details);
    }

    /**
     * 功能说明：静态资源不存在（含浏览器探测路径如 {@code .well-known/...}），返回 404，避免记入 ERROR 堆栈
     *
     * @param e Spring 资源处理器抛出的未找到异常
     * @return HTTP 404，无 body
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Void> handleNoResourceFound(NoResourceFoundException e) {
        String msg = e.getMessage();
        if (msg != null && msg.contains(".well-known")) {
            log.debug("Static resource not found: {}", msg);
        } else {
            log.warn("Static resource not found: {}", msg);
        }
        return ResponseEntity.notFound().build();
    }

    /**
     * 功能说明：兜底处理所有未被前置 handler 捕获的异常，返回 HTTP 500
     * <p>不向客户端暴露内部异常信息（已完整记录在日志中），防止信息泄露</p>
     *
     * @param e 未预期异常
     * @return HTTP 500 响应，错误码 {@code COMMON.500}
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleException(Exception e) {
        log.error("Unexpected exception: {}", e.getMessage(), e);
        return systemException(null);
    }

    /**
     * 功能说明：将所有 FieldError 格式化为可读的 details 字符串
     *
     * @param fieldErrors 校验失败的字段错误列表
     * @return 分号分隔的详情字符串
     */
    private String buildErrorDetails(List<FieldError> fieldErrors) {
        return fieldErrors.stream()
            .map(err -> {
                ExceptionDefinition def = ExceptionRegister.getByCode(err.getDefaultMessage());
                String msg = def != null ? def.getErrorMessage() : "invalid value";
                return err.getField() + ": " + msg;
            })
            .collect(Collectors.joining("; "));
    }

    /**
     * 功能说明：从数据库异常中提取简短的 details 信息（截断到 200 字符以内）
     *
     * @param e 数据库相关异常
     * @return details 字符串，不超过 200 字符
     */
    private String extractDbDetails(Exception e) {
        String msg = e.getMessage();
        if (msg == null) {
            return "Database operation failed";
        }
        if (msg.length() > 200) {
            msg = msg.substring(0, 200) + "...";
        }
        return msg;
    }

    /**
     * 功能说明：构建标准客户端错误响应体
     *
     * @param status  HTTP 状态码
     * @param code    业务错误码
     * @param message 错误描述
     * @param details 补充详情，可为 {@code null}
     * @return 包含 {@code error} 对象的 ResponseEntity
     */
    private ResponseEntity<Map<String, Object>> customerException(int status, String code,
                                                                   String message, String details) {
        Map<String, Object> error = new HashMap<>();
        error.put("code", code);
        error.put("message", message);
        error.put("details", details);
        return ResponseEntity.status(status).body(Map.of("error", error));
    }

    /**
     * 功能说明：构建标准服务端 500 错误响应体
     *
     * @param details 异常消息，可为 {@code null}
     * @return HTTP 500 ResponseEntity
     */
    private ResponseEntity<Map<String, Object>> systemException(String details) {
        Map<String, Object> error = new HashMap<>();
        error.put("code", "COMMON.500");
        error.put("message", "internal server error");
        error.put("details", details);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", error));
    }
}
