package com.wyvern.station.common.filter;

import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

/**
 * 功能说明：将 {@code whereExpression} 字符串解析为 {@link Filter} 列表，支持 AND/OR 逻辑及括号分组
 *
 * <p>语法规则：
 * <ul>
 *   <li>AND 连接：{@code condition1&condition2} 或 {@code condition1 AND condition2}</li>
 *   <li>OR  连接：{@code condition1|condition2} 或 {@code condition1 OR condition2}</li>
 *   <li>括号分组：{@code (condition1|condition2)&condition3}</li>
 * </ul>
 * </p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Slf4j
public class ExpressionParser {

    private ExpressionParser() {}

    /**
     * 功能说明：解析 whereExpression 字符串，返回对应的 {@link Filter} 列表
     *
     * @param expression whereExpression 字符串，可为 {@code null} 或空白
     * @return 解析出的 {@link Filter} 列表；解析失败时返回空列表
     */
    public static List<Filter> parseExpression(String expression) {
        if (expression == null || expression.isBlank()) { return List.of(); }
        try {
            expression = expression.trim()
                .replaceAll("\\s+AND\\s+", "&")
                .replaceAll("\\s+OR\\s+", "|");
            return parseOr(expression, Filter.LogicType.AND);
        } catch (Exception e) {
            log.warn("Failed to parse whereExpression: {}", expression, e);
            return List.of();
        }
    }

    /**
     * 功能说明：在 OR 层面递归拆分表达式
     *
     * @param expr       待解析的表达式片段
     * @param outerLogic 当前片段与上层的逻辑关系
     * @return 解析出的 {@link Filter} 列表
     */
    private static List<Filter> parseOr(String expr, Filter.LogicType outerLogic) {
        List<Filter> result = new ArrayList<>();
        List<String> parts = splitByDelimiter(expr, '|');
        if (parts.size() == 1) { return parseAnd(expr, outerLogic); }
        for (int i = 0; i < parts.size(); i++) {
            Filter.LogicType lt = i == 0 ? outerLogic : Filter.LogicType.OR;
            result.addAll(parseAnd(parts.get(i), lt));
        }
        return result;
    }

    /**
     * 功能说明：在 AND 层面递归拆分表达式
     *
     * @param expr       待解析的表达式片段
     * @param outerLogic 当前片段与上层的逻辑关系
     * @return 解析出的 {@link Filter} 列表
     */
    private static List<Filter> parseAnd(String expr, Filter.LogicType outerLogic) {
        List<Filter> result = new ArrayList<>();
        List<String> parts = splitByDelimiter(expr, '&');
        for (int i = 0; i < parts.size(); i++) {
            String part = parts.get(i).trim();
            Filter.LogicType lt = i == 0 ? outerLogic : Filter.LogicType.AND;
            if (part.startsWith("(") && part.endsWith(")")) {
                result.addAll(parseOr(part.substring(1, part.length() - 1), lt));
            } else {
                Filter f = parseCondition(part, lt);
                if (f != null) { result.add(f); }
            }
        }
        return result;
    }

    /**
     * 功能说明：按指定分隔符拆分字符串，忽略括号内部的分隔符
     *
     * @param expr      待拆分的字符串
     * @param delimiter 分隔符字符
     * @return 拆分后的子字符串列表
     */
    private static List<String> splitByDelimiter(String expr, char delimiter) {
        List<String> parts = new ArrayList<>();
        int depth = 0, start = 0;
        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            } else if (c == delimiter && depth == 0) {
                parts.add(expr.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(expr.substring(start));
        return parts;
    }

    /**
     * 功能说明：解析单条件字符串 {@code field_op=value}，生成一个 {@link Filter}
     *
     * @param condition 单条件字符串
     * @param logicType 与前一条件的逻辑关系
     * @return 解析出的 {@link Filter}；格式不合法时返回 {@code null}
     */
    private static Filter parseCondition(String condition, Filter.LogicType logicType) {
        int eq = condition.indexOf('=');
        if (eq <= 0) { return null; }
        String paramName = condition.substring(0, eq).trim();
        String value = condition.substring(eq + 1).trim();
        String[] ops = {"is_not_null","is_null","between","ilike","like","not_in","in","gte","lte","gt","lt","ne","eq"};
        for (String op : ops) {
            String suffix = "_" + op;
            if (paramName.endsWith(suffix)) {
                String field = paramName.substring(0, paramName.length() - suffix.length());
                if (!field.isEmpty()) { return new Filter(field, op, value, logicType, true); }
            }
        }
        return null;
    }
}
