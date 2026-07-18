package com.wyvern.mcpserver.app.service;

public interface DemoToolMcpService {

    String getCurrentTime();

    String echo(String message);

    String calculate(String operation, double a, double b);

    String generateRandomString(int length);

    String checkPalindrome(String text);

    String generateUuid();

    String convertCase(String text, String caseType);
}
