package com.wyvern.mcpserver.app.service.impl;

import com.wyvern.mcpserver.app.service.DemoToolMcpService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Slf4j
@Service
public class DemoToolMcpServiceImpl implements DemoToolMcpService {

    @Override
    public String getCurrentTime() {
        LocalDateTime now = LocalDateTime.now();
        String formattedTime = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        return String.format("当前服务器时间：%s", formattedTime);
    }

    @Override
    public String echo(String message) {
        if (message == null || message.trim().isEmpty()) {
            return "Error: 消息内容不能为空";
        }
        return String.format("Echo: %s (处理时间: %s)",
                message,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
    }

    @Override
    public String calculate(String operation, double a, double b) {
        try {
            BigDecimal numA = BigDecimal.valueOf(a);
            BigDecimal numB = BigDecimal.valueOf(b);
            BigDecimal result;
            String operator;

            switch (operation.toLowerCase()) {
                case "add", "+" -> {
                    result = numA.add(numB);
                    operator = "+";
                }
                case "subtract", "sub", "-" -> {
                    result = numA.subtract(numB);
                    operator = "-";
                }
                case "multiply", "mul", "*" -> {
                    result = numA.multiply(numB);
                    operator = "*";
                }
                case "divide", "div", "/" -> {
                    if (numB.compareTo(BigDecimal.ZERO) == 0) {
                        return "Error: 除数不能为零";
                    }
                    result = numA.divide(numB, 10, RoundingMode.HALF_UP);
                    operator = "/";
                }
                default -> {
                    return String.format("Error: 不支持的操作 '%s'。支持的操作: add, subtract, multiply, divide", operation);
                }
            }

            return String.format("计算结果: %s %s %s = %s",
                numA.stripTrailingZeros().toPlainString(),
                operator,
                numB.stripTrailingZeros().toPlainString(),
                result.stripTrailingZeros().toPlainString());

        } catch (Exception e) {
            log.error("计算失败", e);
            return "Error: 计算失败 - " + e.getMessage();
        }
    }

    @Override
    public String generateRandomString(int length) {
        if (length <= 0) {
            return "Error: 长度必须大于0";
        }
        if (length > 1000) {
            return "Error: 长度不能超过1000";
        }

        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < length; i++) {
            int index = (int) (Math.random() * chars.length());
            result.append(chars.charAt(index));
        }
        return String.format("生成的随机字符串(长度%d): %s", length, result.toString());
    }

    @Override
    public String checkPalindrome(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "Error: 文本不能为空";
        }

        String cleaned = text.replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
        if (cleaned.isEmpty()) {
            return "Error: 文本不包含有效字符";
        }

        boolean isPalindrome = cleaned.equals(new StringBuilder(cleaned).reverse().toString());
        return String.format("文本 \"%s\" %s回文\n清理后的文本: \"%s\"",
                text,
                isPalindrome ? "是" : "不是",
                cleaned);
    }

    @Override
    public String generateUuid() {
        return String.format("生成的UUID: %s", UUID.randomUUID().toString());
    }

    @Override
    public String convertCase(String text, String caseType) {
        if (text == null || text.trim().isEmpty()) {
            return "Error: 文本不能为空";
        }
        if (caseType == null || caseType.trim().isEmpty()) {
            return "Error: 转换类型不能为空";
        }

        String result = switch (caseType.toLowerCase()) {
            case "upper" -> text.toUpperCase();
            case "lower" -> text.toLowerCase();
            case "title" -> {
                String[] words = text.toLowerCase().split("\\s+");
                StringBuilder titleCase = new StringBuilder();
                for (String word : words) {
                    if (!word.isEmpty()) {
                        if (!titleCase.isEmpty()) {
                            titleCase.append(" ");
                        }
                        titleCase.append(Character.toUpperCase(word.charAt(0)))
                                .append(word.substring(1));
                    }
                }
                yield titleCase.toString();
            }
            default -> String.format("Error: 不支持的转换类型 '%s'。支持的类型: upper, lower, title", caseType);
        };

        if (result.startsWith("Error:")) {
            return result;
        }
        return String.format("文本转换结果(%s): %s", caseType, result);
    }
}
