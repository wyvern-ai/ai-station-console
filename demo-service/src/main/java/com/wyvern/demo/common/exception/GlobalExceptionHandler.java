package com.wyvern.demo.common.exception;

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
 *   "error": { "code": "TASK.1101", "message": "Task not found", "details": "..." }
 * }
 * }</pre>
 * </p>
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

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

    @ExceptionHandler(HttpMessageException.class)
    public ResponseEntity<?> handleHttpMessageException(HttpMessageException e) {
        log.warn("Business exception: {}", e.getMessage());
        return customerException(e.getHttpStatusCode(), e.getErrorCode(), e.getMessage(), e.getDetails());
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<?> handleDuplicateKeyException(DuplicateKeyException e) {
        log.warn("Duplicate key: {}", e.getMessage());
        return customerException(400, "DATABASE.1001", "Record already exists", extractDbDetails(e));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> handleDataIntegrityViolation(DataIntegrityViolationException e) {
        log.warn("Data integrity violation: {}", e.getMessage());
        String msg = e.getMessage();
        String code = "DATABASE.1006";
        if (msg != null && (msg.contains("unique") || msg.contains("duplicate"))) {
            code = "DATABASE.1001";
        } else if (msg != null && msg.contains("foreign key")) {
            code = "DATABASE.1002";
        } else if (msg != null && msg.contains("not null")) {
            code = "DATABASE.1003";
        }
        return customerException(400, code, "Data validation failed", extractDbDetails(e));
    }

    @ExceptionHandler(SQLException.class)
    public ResponseEntity<?> handleSQLException(SQLException e) {
        log.warn("SQL exception: {}", e.getMessage());
        return customerException(400, "DATABASE.1005", "Database operation failed", extractDbDetails(e));
    }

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

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Void> handleNoResourceFound(NoResourceFoundException e) {
        log.warn("Static resource not found: {}", e.getMessage());
        return ResponseEntity.notFound().build();
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleException(Exception e) {
        log.error("Unexpected exception: {}", e.getMessage(), e);
        return systemException(null);
    }

    private String buildErrorDetails(List<FieldError> fieldErrors) {
        return fieldErrors.stream()
                .map(err -> {
                    ExceptionDefinition def = ExceptionRegister.getByCode(err.getDefaultMessage());
                    String msg = def != null ? def.getErrorMessage() : "invalid value";
                    return err.getField() + ": " + msg;
                })
                .collect(Collectors.joining("; "));
    }

    private String extractDbDetails(Exception e) {
        String msg = e.getMessage();
        if (msg == null) return "Database operation failed";
        return msg.length() > 200 ? msg.substring(0, 200) + "..." : msg;
    }

    private ResponseEntity<Map<String, Object>> customerException(int status, String code,
                                                                    String message, String details) {
        Map<String, Object> error = new HashMap<>();
        error.put("code", code);
        error.put("message", message);
        error.put("details", details);
        return ResponseEntity.status(status).body(Map.of("error", error));
    }

    private ResponseEntity<Map<String, Object>> systemException(String details) {
        Map<String, Object> error = new HashMap<>();
        error.put("code", "COMMON.500");
        error.put("message", "internal server error");
        error.put("details", details);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", error));
    }
}
