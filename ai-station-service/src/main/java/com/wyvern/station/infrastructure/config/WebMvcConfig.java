package com.wyvern.station.infrastructure.config;

import com.wyvern.station.infrastructure.handler.FormPropertyArgumentHandler;
import com.wyvern.station.infrastructure.interceptor.UserContextInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * 功能说明：全局 MVC 配置
 * <p>注册用户上下文拦截器、FormProperty 参数解析器，
 * 配置静态资源映射（嵌入式前端）和消息转换器</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    /**
     * 用户上下文拦截器
     */
    private final UserContextInterceptor userContextInterceptor;

    /**
     * 功能说明：注册用户上下文拦截器
     *
     * <p>只拦截 {@code /api/**} 业务接口；以下路径显式排除：
     * <ul>
     *   <li>Swagger UI / OpenAPI 文档（{@code /swagger-ui/**}、{@code /v3/api-docs/**}）</li>
     *   <li>Spring Actuator（{@code /actuator/**}）</li>
     *   <li>Druid 监控后台（{@code /druid/**}）</li>
     *   <li>前端静态资源（{@code /assets/**}、根路径与 index.html）</li>
     * </ul>
     * WebSocket 路径（{@code /ws/**}）由 JSR-356 容器管理，不经过 Spring MVC 拦截器，
     * 其鉴权在 {@link com.wyvern.station.adapter.websocket.LogWebSocketEndpoint} 内部处理。</p>
     *
     * @param registry 拦截器注册中心
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(userContextInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/actuator/**",
                        "/druid/**",
                        "/assets/**",
                        "/",
                        "/index.html",
                        "/favicon.ico",
                        "/api/v1/image-builds/context/**"
                );
    }

    /**
     * 功能说明：注册 FormProperty 参数解析器
     *
     * @param resolvers 参数解析器列表
     */
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new FormPropertyArgumentHandler());
    }

    /**
     * 功能说明：配置前端静态资源映射
     *
     * @param registry 资源处理器注册中心
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new SpaFallbackResourceResolver());
    }

    /**
     * 功能说明：根路径与 favicon 兼容
     * <ul>
     *   <li>{@code /} 转发到 {@code index.html}，避免仅依赖 SPA fallback 时首页偶发 404</li>
     *   <li>浏览器默认请求 {@code /favicon.ico}，构建产物仅有 {@code /logo.svg} 时重定向</li>
     * </ul>
     */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
        registry.addRedirectViewController("/favicon.ico", "/logo.svg");
    }

    /**
     * 功能说明：扩展消息转换器
     *
     * @param converters 消息转换器列表
     */
    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        converter.setSupportedMediaTypes(List.of(
            MediaType.APPLICATION_JSON,
            MediaType.APPLICATION_OCTET_STREAM,
            new MediaType("application", "*+json")
        ));
        converters.add(converter);
    }
}
