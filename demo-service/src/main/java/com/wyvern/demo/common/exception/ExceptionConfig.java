package com.wyvern.demo.common.exception;

import org.springframework.context.annotation.Configuration;

/**
 * 功能说明：注册所有业务异常枚举到 {@link ExceptionRegister}
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Configuration
public class ExceptionConfig {

    public ExceptionConfig() {
        ExceptionRegister.register(TaskExceptionEnum.class);
    }
}
