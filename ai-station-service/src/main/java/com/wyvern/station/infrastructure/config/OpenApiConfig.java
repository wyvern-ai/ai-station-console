package com.wyvern.station.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 功能说明：Swagger / OpenAPI 文档配置
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Configuration
public class OpenApiConfig {

    /**
     * 功能说明：配置 OpenAPI 基本信息，无鉴权场景不添加 Security Scheme
     *
     * @return 自定义 {@link OpenAPI} 实例
     */
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("AI Station Console API")
                        .version("1.0.0")
                        .description("AI Station Console — k3s 轻量级管理服务 API 文档"));
    }
}
