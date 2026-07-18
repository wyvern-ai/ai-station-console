package com.wyvern.station.common.enumeration;

import com.wyvern.station.common.exception.ExceptionDefinition;
import lombok.Getter;

/**
 * 功能说明：告警模块业务异常枚举
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Getter
public enum AlertExceptionEnum implements ExceptionDefinition {

    // 参数校验 1000-1099
    RULE_NAME_BLANK("ALERT.1001", "Alert rule name cannot be blank", "告警规则名称不能为空"),
    RULE_TYPE_BLANK("ALERT.1002", "Alert rule type cannot be blank", "告警规则类型不能为空"),

    // 业务逻辑 1100-1199
    RULE_NOT_FOUND("ALERT.1101", "Alert rule not found", "告警规则不存在"),
    EVENT_NOT_FOUND("ALERT.1102", "Alert event not found", "告警事件不存在"),
    EVENT_ALREADY_RESOLVED("ALERT.1103", "Alert event is already resolved", "告警事件已处理"),
    RULE_NAME_EXISTS("ALERT.1104", "Alert rule name already exists", "告警规则名称已存在");

    private final String errorCode;
    private final String errorMessage;
    private final String errorMessageZn;

    AlertExceptionEnum(String errorCode, String errorMessage, String errorMessageZn) {
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.errorMessageZn = errorMessageZn;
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
