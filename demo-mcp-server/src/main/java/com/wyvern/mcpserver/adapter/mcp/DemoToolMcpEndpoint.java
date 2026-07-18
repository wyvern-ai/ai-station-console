package com.wyvern.mcpserver.adapter.mcp;

import com.wyvern.mcpserver.app.service.DemoToolMcpService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@RequiredArgsConstructor
@Component
@Slf4j
public class DemoToolMcpEndpoint {

    private final DemoToolMcpService demoToolMcpService;

    @Tool(description = "获取当前服务器时间", returnDirect = true)
    public String getCurrentTime() {
        log.info("MCP 调用：获取当前服务器时间");
        return demoToolMcpService.getCurrentTime();
    }

    @Tool(description = "回显输入的文本内容，用于测试MCP协议", returnDirect = true)
    public String echo(@ToolParam(description = "要回显的消息内容") String message) {
        log.info("MCP 调用：回显消息，message: {}", message);
        return demoToolMcpService.echo(message);
    }

    @Tool(description = "执行基本的数学计算操作（加、减、乘、除）", returnDirect = true)
    public String calculate(
            @ToolParam(description = "计算操作类型：add, subtract, multiply, divide") String operation,
            @ToolParam(description = "第一个操作数") double a,
            @ToolParam(description = "第二个操作数") double b) {
        log.info("MCP 调用：数学计算，operation: {}, a: {}, b: {}", operation, a, b);
        return demoToolMcpService.calculate(operation, a, b);
    }

    @Tool(description = "生成指定长度的随机字符串", returnDirect = true)
    public String generateRandomString(@ToolParam(description = "字符串长度（1-1000）") int length) {
        log.info("MCP 调用：生成随机字符串，length: {}", length);
        return demoToolMcpService.generateRandomString(length);
    }

    @Tool(description = "检查字符串是否为回文", returnDirect = true)
    public String checkPalindrome(@ToolParam(description = "要检查的文本") String text) {
        log.info("MCP 调用：检查回文，text: {}", text);
        return demoToolMcpService.checkPalindrome(text);
    }

    @Tool(description = "生成UUID（通用唯一标识符）", returnDirect = true)
    public String generateUuid() {
        log.info("MCP 调用：生成UUID");
        return demoToolMcpService.generateUuid();
    }

    @Tool(description = "转换文本大小写", returnDirect = true)
    public String convertCase(
            @ToolParam(description = "要转换的文本") String text,
            @ToolParam(description = "转换类型：upper, lower, title") String caseType) {
        log.info("MCP 调用：转换文本大小写，text: {}, caseType: {}", text, caseType);
        return demoToolMcpService.convertCase(text, caseType);
    }
}
