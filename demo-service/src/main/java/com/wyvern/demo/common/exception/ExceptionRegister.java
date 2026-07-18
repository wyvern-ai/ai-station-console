package com.wyvern.demo.common.exception;

import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 功能说明：业务异常枚举的全局注册中心（静态工具类）
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Slf4j
public class ExceptionRegister {

    private static final Map<String, ExceptionDefinition> EXCEPTION_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Boolean> REGISTERED_CLASSES = new ConcurrentHashMap<>();

    private ExceptionRegister() {}

    /**
     * 功能说明：将指定枚举类的所有常量注册到全局缓存中
     *
     * @param <T>       枚举类型，必须同时实现 {@link ExceptionDefinition}
     * @param enumClass 待注册的枚举 Class
     */
    public static <T extends Enum<T> & ExceptionDefinition> void register(Class<T> enumClass) {
        if (enumClass == null || REGISTERED_CLASSES.containsKey(enumClass)) {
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
     *
     * @param errorCode 错误码
     * @return 对应的 {@link ExceptionDefinition}，未注册时返回 {@code null}
     */
    public static ExceptionDefinition getByCode(String errorCode) {
        return EXCEPTION_CACHE.get(errorCode);
    }
}
