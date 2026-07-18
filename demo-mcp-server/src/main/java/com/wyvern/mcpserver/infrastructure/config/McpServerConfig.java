package com.wyvern.mcpserver.infrastructure.config;

import com.wyvern.mcpserver.adapter.mcp.DemoToolMcpEndpoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class McpServerConfig {

    @Bean
    public ToolCallbackProvider demoTools(DemoToolMcpEndpoint demoToolMcpEndpoint) {
        return MethodToolCallbackProvider.builder()
            .toolObjects(demoToolMcpEndpoint)
            .build();
    }
}
