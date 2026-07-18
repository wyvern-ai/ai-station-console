package com.wyvern.station.common.exception;

import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 功能说明：业务异常枚举的全局注册中心（静态工具类）
 * <p>所有实现了 {@link ExceptionDefinition} 的枚举类，必须在应用启动时通过
 * {@link #register(Class)} 完成注册，否则 {@link GlobalExceptionHandler} 无法将
 * 参数校验的 message 代码映射到对应的错误描述</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Slf4j
public class ExceptionRegister {

    /**
     * 错误码到异常定义的全局映射缓存
     */
    private static final Map<String, ExceptionDefinition> EXCEPTION_CACHE = new ConcurrentHashMap<>();

    /**
     * 已注册的枚举类集合，防止重复注册
     */
    private static final Map<Class<?>, Boolean> REGISTERED_CLASSES = new ConcurrentHashMap<>();

    private ExceptionRegister() {}

    /**
     * 功能说明：将指定枚举类的所有常量注册到全局缓存中
     * <p>同一枚举类重复注册时会被忽略，注册是幂等操作</p>
     *
     * @param <T>       枚举类型，必须同时实现 {@link ExceptionDefinition}
     * @param enumClass 待注册的枚举 Class，传入 {@code null} 时静默忽略
     */
    public static <T extends Enum<T> & ExceptionDefinition> void register(Class<T> enumClass) {
        if (enumClass == null) {
            return;
        }
        if (REGISTERED_CLASSES.containsKey(enumClass)) {
            return;
        }
        try {
            T[] enumConstants = enumClass.getEnumConstants();
            if (enumConstants != null) {
                for (T exception : enumConstants) {
                    EXCEPTION_CACHE.put(exception.getErrorCode(), exception);
                }
                REGISTERED_CLASSES.put(enumClass, true);
                log.info("Registered exception enum: {}", enumClass.getSimpleName());
            }
        } catch (Exception e) {
            log.error("Failed to register exception enum: {}", enumClass.getSimpleName(), e);
        }
    }

    /**
     * 功能说明：根据错误码查找对应的异常定义
     * <p>主要供 {@link GlobalExceptionHandler} 在处理参数校验异常时调用</p>
     *
     * @param errorCode 错误码，例如 {@code "APP.1001"}
     * @return 对应的 {@link ExceptionDefinition}，未注册时返回 {@code null}
     */
    public static ExceptionDefinition getByCode(String errorCode) {
        return EXCEPTION_CACHE.get(errorCode);
    }
}
