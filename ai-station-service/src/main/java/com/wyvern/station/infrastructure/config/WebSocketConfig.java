package com.wyvern.station.infrastructure.config;

import com.wyvern.station.adapter.websocket.LogWebSocketEndpoint;
import jakarta.annotation.PreDestroy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

/**
 * 功能说明：WebSocket 配置
 * <p>同时支持以下 WebSocket 用途：<br>
 *   1. 实时日志流（/ws/logs/{namespace}/{podName}）<br>
 *   2. 容器交互终端（/ws/exec/{namespace}/{podName}）<br>
 *   3. 资源状态推送（预留）<br>
 * </p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    /**
     * 功能说明：注册 ServerEndpointExporter，使 @ServerEndpoint 注解生效（Tomcat 嵌入式容器）
     *
     * @return ServerEndpointExporter Bean
     */
    @Bean
    public ServerEndpointExporter serverEndpointExporter() {
        return new ServerEndpointExporter();
    }

    /**
     * 功能说明：注册基于 Spring WebSocket 的处理器（用于状态广播）
     * <p>实际日志流使用 JSR-356 @ServerEndpoint，在 LogWebSocketEndpoint 中定义</p>
     *
     * @param registry WebSocket 处理器注册表
     */
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // 预留给未来扩展（如 STOMP + SockJS 状态推送）
    }

    /**
     * 功能说明：Spring 容器关闭时优雅关闭日志推送线程池
     * <p>{@link LogWebSocketEndpoint#executor} 是 static 字段（@ServerEndpoint 每次连接创建新实例），
     * 无法通过实例 @PreDestroy 管理，因此委托此 Bean 统一处理</p>
     */
    @PreDestroy
    public void destroyExecutor() {
        LogWebSocketEndpoint.shutdownExecutor();
    }
}
