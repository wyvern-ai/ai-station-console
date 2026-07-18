package com.wyvern.station.common.filter;

import com.wyvern.station.infrastructure.annotation.FormProperty;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * 功能说明：将 XxxFilter POJO 反射解析为 {@link Filter} 列表，供 {@link QueryWrapperBuilder} 使用
 *
 * <p>解析规则：遍历 POJO 的所有字段，跳过值为 {@code null} 的字段；
 * 若字段标注了 {@link FormProperty}，则以注解的 {@code value()} 作为参数名，否则以字段名本身作为参数名。
 * 参数名须以 {@code _} 加操作符结尾（如 {@code name_like}），才能被解析为有效 {@link Filter}；
 * 格式不匹配时静默忽略并打印 debug 日志。</p>
 *
 * <p>特殊字段：名为 {@code whereExpression} 的 {@code String} 字段会被解析为复合条件表达式，
 * 由 {@link ExpressionParser} 单独处理。</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Slf4j
public class FilterParser {

    /**
     * 支持的操作符集合
     */
    private static final Set<String> SUPPORTED_OPERATORS = Set.of(
        "eq", "ne", "gt", "gte", "lt", "lte", "like", "ilike",
        "not_in", "in", "between", "is_null", "is_not_null"
    );

    /**
     * 按长度降序排列，优先匹配较长操作符
     */
    private static final List<String> OPERATORS_BY_LENGTH = SUPPORTED_OPERATORS.stream()
        .sorted(Comparator.comparingInt(String::length).reversed())
        .toList();

    private FilterParser() {}

    /**
     * 功能说明：从 filter 对象解析所有非 {@code null} 字段，生成对应的 {@link Filter} 列表
     *
     * @param filterObject XxxFilter 实例，可为 {@code null}（返回空列表）
     * @return 解析出的 {@link Filter} 列表
     */
    public static List<Filter> parseFromObject(Object filterObject) {
        if (filterObject == null) { return List.of(); }
        List<Filter> filters = new ArrayList<>();
        for (Field field : filterObject.getClass().getDeclaredFields()) {
            field.setAccessible(true);
            try {
                Object value = field.get(filterObject);
                if (value == null) { continue; }
                if ("whereExpression".equals(field.getName()) && value instanceof String expr) {
                    if (!expr.isBlank()) { filters.addAll(ExpressionParser.parseExpression(expr)); }
                    continue;
                }
                FormProperty fp = field.getAnnotation(FormProperty.class);
                String paramName = fp != null ? fp.value() : field.getName();
                Filter filter = parseParameterName(paramName, value.toString());
                if (filter != null) { filters.add(filter); }
            } catch (IllegalAccessException e) {
                log.warn("Cannot access field: {}", field.getName());
            }
        }
        return filters;
    }

    /**
     * 功能说明：将参数名解析为一条 {@link Filter}
     *
     * @param paramName URL 参数名，例如 {@code name_like}
     * @param value     参数值字符串
     * @return 解析成功的 {@link Filter}；不符合约定时返回 {@code null}
     */
    private static Filter parseParameterName(String paramName, String value) {
        for (String op : OPERATORS_BY_LENGTH) {
            String suffix = "_" + op;
            if (paramName.endsWith(suffix)) {
                String field = paramName.substring(0, paramName.length() - suffix.length());
                if (!field.isEmpty()) { return new Filter(field, op, value); }
            }
        }
        log.debug("Cannot parse filter parameter: {}", paramName);
        return null;
    }
}
