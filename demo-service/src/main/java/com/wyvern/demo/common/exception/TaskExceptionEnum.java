package com.wyvern.demo.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：任务模块业务异常枚举
 * <p>错误码范围：TASK.1100–1199 业务逻辑</p>
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum TaskExceptionEnum implements ExceptionDefinition {

    TASK_NOT_FOUND("TASK.1101", "Task not found", "任务不存在"),
    TASK_STATUS_INVALID("TASK.1102", "Invalid task status", "任务状态无效，只允许 PENDING / IN_PROGRESS / DONE"),
    TASK_TITLE_REQUIRED("TASK.1103", "Task title is required", "任务标题不能为空");

    private final String errorCode;
    private final String errorMessage;
    private final String errorMessageZn;
}
