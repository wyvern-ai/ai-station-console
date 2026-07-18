package com.wyvern.station.infrastructure.config;

import com.wyvern.station.common.enumeration.AlertExceptionEnum;
import com.wyvern.station.common.enumeration.AppTemplateExceptionEnum;
import com.wyvern.station.common.enumeration.DeploymentExceptionEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.ExceptionRegister;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

/**
 * 功能说明：业务异常枚举注册配置，在应用启动时将各模块 XxxExceptionEnum 注册到 ExceptionRegister
 * <p>每新增一个模块的 ExceptionEnum，均需在 registerExceptions() 中追加注册</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Configuration
public class ExceptionConfig {

    /**
     * 功能说明：注册所有业务异常枚举，Spring 容器初始化完成后自动执行
     */
    @PostConstruct
    public void registerExceptions() {
        ExceptionRegister.register(CommonExceptionEnum.class);
        ExceptionRegister.register(AppTemplateExceptionEnum.class);
        ExceptionRegister.register(DeploymentExceptionEnum.class);
        ExceptionRegister.register(AlertExceptionEnum.class);
        log.info("[Exception] 所有业务异常枚举注册完成");
    }
}
