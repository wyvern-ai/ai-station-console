package com.wyvern.station.common.enumeration;

import com.wyvern.station.common.exception.ExceptionDefinition;
import lombok.Getter;

/**
 * 功能说明：应用模板模块业务异常枚举
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Getter
public enum AppTemplateExceptionEnum implements ExceptionDefinition {

    // 参数校验 1000-1099
    TEMPLATE_KEY_BLANK("TMPL.1001", "Template key cannot be blank", "模板标识不能为空"),
    TEMPLATE_NAME_BLANK("TMPL.1002", "Template name cannot be blank", "模板名称不能为空"),
    TEMPLATE_SCHEMA_INVALID("TMPL.1003", "Template schema JSON is invalid", "模板 Schema JSON 格式非法"),
    TEMPLATE_STATUS_INVALID("TMPL.1004", "Status must be active or inactive", "模板状态值非法，只允许 active 或 inactive"),

    // 业务逻辑 1100-1199
    TEMPLATE_NOT_FOUND("TMPL.1101", "App template not found", "应用模板不存在"),
    TEMPLATE_KEY_EXISTS("TMPL.1102", "Template key already exists", "模板标识已存在"),
    TEMPLATE_DISABLED("TMPL.1103", "App template is disabled", "应用模板已禁用，无法部署");

    private final String errorCode;
    private final String errorMessage;
    private final String errorMessageZn;

    AppTemplateExceptionEnum(String errorCode, String errorMessage, String errorMessageZn) {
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
