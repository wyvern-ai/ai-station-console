package com.wyvern.demo.common.exception;

/**
 * 功能说明：业务异常枚举的统一契约接口
 * <p>所有业务异常枚举（如 {@code TaskExceptionEnum}）均需实现此接口</p>
 * <p>命名规范：错误码格式为 {@code MODULE.NNNN}，例如 {@code TASK.1101}</p>
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
public interface ExceptionDefinition {

    /**
     * 功能说明：返回唯一错误码，格式为 {@code MODULE.NNNN}
     *
     * @return 错误码字符串，不能为 {@code null}
     */
    String getErrorCode();

    /**
     * 功能说明：返回英文错误描述
     *
     * @return 英文错误信息
     */
    String getErrorMessage();

    /**
     * 功能说明：返回中文错误描述，用于内部日志或多语言场景
     *
     * @return 中文错误信息
     */
    String getErrorMessageZn();

    /**
     * 功能说明：返回补充的错误详情，默认为 {@code null}
     *
     * @return 详情字符串，可为 {@code null}
     */
    default String getErrorDetails() {
        return null;
    }
}
