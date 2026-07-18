package com.wyvern.station.common.filter;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.util.List;

/**
 * 功能说明：将 {@link Filter} 列表转换为 MyBatis-Plus {@link QueryWrapper} 条件
 * <p>来源分组规则：非 expression 来源的 Filter 直接追加到 wrapper 顶层（AND 连接）；
 * 来自 whereExpression 的 Filter 整体包裹在一个 {@code .and(...)} 括号中</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Slf4j
public class QueryWrapperBuilder {

    private QueryWrapperBuilder() {}

    /**
     * 功能说明：根据 {@link Filter} 列表构建 {@link QueryWrapper}
     *
     * @param <T>     实体类型
     * @param filters Filter 列表
     * @return 包含所有过滤条件的 QueryWrapper
     */
    public static <T> QueryWrapper<T> buildQuery(List<Filter> filters) {
        QueryWrapper<T> wrapper = new QueryWrapper<>();
        if (filters == null || filters.isEmpty()) { return wrapper; }
        List<Filter> simple = filters.stream().filter(f -> !f.isFromExpression()).toList();
        List<Filter> expr = filters.stream().filter(Filter::isFromExpression).toList();
        for (Filter f : simple) { applyFilter(wrapper, f); }
        if (!expr.isEmpty()) {
            wrapper.and(w -> {
                for (int i = 0; i < expr.size(); i++) {
                    Filter f = expr.get(i);
                    if (i > 0 && f.getLogicType() == Filter.LogicType.OR) { w.or(); }
                    applyFilter(w, f);
                }
            });
        }
        return wrapper;
    }

    /**
     * 功能说明：向 wrapper 追加排序条件，驼峰字段名自动转下划线
     *
     * @param <T>       实体类型
     * @param wrapper   待追加排序条件的 QueryWrapper
     * @param field     排序字段名
     * @param direction 排序方向，{@code "asc"} 或 {@code "desc"}
     */
    public static <T> void sort(QueryWrapper<T> wrapper, String field, String direction) {
        if (!StringUtils.hasText(field)) { return; }
        String col = camelToUnderscore(field);
        if ("asc".equalsIgnoreCase(direction)) { wrapper.orderByAsc(col); }
        else { wrapper.orderByDesc(col); }
    }

    /**
     * 功能说明：将单条 {@link Filter} 应用到 {@link QueryWrapper}
     *
     * @param <T>     实体类型
     * @param wrapper 目标 QueryWrapper
     * @param filter  待应用的过滤条件
     */
    private static <T> void applyFilter(QueryWrapper<T> wrapper, Filter filter) {
        String col = camelToUnderscore(filter.getField());
        String val = filter.getValue();
        boolean hasVal = StringUtils.hasText(val);
        switch (filter.getOperator()) {
            case "eq"          -> wrapper.eq(hasVal, col, convertValue(val, col));
            case "ne"          -> wrapper.ne(hasVal, col, convertValue(val, col));
            case "gt"          -> wrapper.gt(hasVal, col, convertValue(val, col));
            case "gte"         -> wrapper.ge(hasVal, col, convertValue(val, col));
            case "lt"          -> wrapper.lt(hasVal, col, convertValue(val, col));
            case "lte"         -> wrapper.le(hasVal, col, convertValue(val, col));
            case "like"        -> wrapper.like(hasVal, col, val);
            case "ilike"       -> { if (hasVal) wrapper.apply(col + " ILIKE {0}", "%" + val + "%"); }
            case "in"          -> { List<String> vals = filter.getInValues(); wrapper.in(!vals.isEmpty(), col, vals); }
            case "not_in"      -> { List<String> vals = filter.getInValues(); wrapper.notIn(!vals.isEmpty(), col, vals); }
            case "between"     -> { String min = filter.getBetweenMin(); String max = filter.getBetweenMax();
                                    if (min != null) wrapper.ge(col, convertValue(min, col));
                                    if (max != null) wrapper.le(col, convertValue(max, col)); }
            case "is_null"     -> wrapper.isNull(col);
            case "is_not_null" -> wrapper.isNotNull(col);
            default            -> throw new IllegalArgumentException(
                    "不支持的过滤操作符: " + filter.getOperator() + "（字段: " + col + "）");
        }
    }

    /**
     * 功能说明：根据列名语义对字符串值做类型转换
     *
     * @param value  原始字符串值，可为 {@code null}
     * @param column 目标列名（下划线格式）
     * @return 转换后的对象
     */
    private static Object convertValue(String value, String column) {
        if (value == null) { return null; }
        if (column.endsWith("_at") || column.endsWith("_time") || column.endsWith("_date")) {
            try { return Timestamp.valueOf(value.replace("T", " ").replace("Z", "")); }
            catch (Exception e) {
                log.warn("[QueryWrapperBuilder] 时间字段 '{}' 解析失败，原始值 '{}' 将作为字符串处理: {}",
                        column, value, e.getMessage());
            }
        }
        if ("true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value)) {
            return Boolean.parseBoolean(value);
        }
        return value;
    }

    /**
     * 功能说明：将驼峰字符串转换为下划线格式，例如 {@code createdAt} 转为 {@code created_at}
     *
     * @param camel 驼峰字符串，可为 {@code null}
     * @return 下划线格式字符串
     */
    public static String camelToUnderscore(String camel) {
        if (camel == null) { return null; }
        return camel.replaceAll("([A-Z])", "_$1").toLowerCase();
    }
}
