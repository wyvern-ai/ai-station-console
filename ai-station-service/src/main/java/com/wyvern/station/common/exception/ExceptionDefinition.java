package com.wyvern.station.common.exception;

/**
 * 功能说明：业务异常枚举的统一契约接口
 * <p>所有业务异常枚举（如 {@code AppExceptionEnum}）均需实现此接口，
 * 并在 {@link ExceptionRegister} 中注册后方可被 {@link GlobalExceptionHandler} 识别</p>
 * <p>命名规范：错误码格式为 {@code MODULE.NNNN}，例如 {@code APP.1101}；
 * 1000–1099 保留给参数校验，1100–1199 保留给业务逻辑</p>
 *
 * @author wyvern
 * @since 2026-03-25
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
     * 功能说明：返回英文错误描述，作为 HTTP 响应体中的 {@code message} 字段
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
     * <p>需要携带额外上下文时可在枚举中覆写此方法</p>
     *
     * @return 详情字符串，可为 {@code null}
     */
    default String getErrorDetails() {
        return null;
    }
}
