package com.wyvern.station.common.filter;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.List;

/**
 * 功能说明：表示一条结构化的查询过滤条件
 * <p>由 {@link FilterParser} 从 XxxFilter 对象解析生成，
 * 或由 {@link ExpressionParser} 从 {@code whereExpression} 字符串解析生成，
 * 最终由 {@link QueryWrapperBuilder} 转换为 MyBatis-Plus QueryWrapper 条件</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Data
@NoArgsConstructor
public class Filter {

    /**
     * 数据库列名（下划线格式，如 {@code created_at}）
     */
    private String field;

    /**
     * 操作符代码，见 {@link FilterOperatorEnum}
     */
    private String operator;

    /**
     * 过滤值；{@code in} 操作符时为逗号分隔列表，{@code between} 时为 {@code min,max}
     */
    private String value;

    /**
     * 与前一条件的逻辑关系（AND/OR），首条默认 AND
     */
    private LogicType logicType = LogicType.AND;

    /**
     * 标记是否来自 whereExpression（影响 QueryWrapper 括号分组策略）
     */
    private boolean fromExpression = false;

    /**
     * 与前一条件的逻辑连接类型
     */
    public enum LogicType {
        /**
         * AND 连接
         */
        AND,
        /**
         * OR 连接
         */
        OR
    }

    /**
     * 功能说明：构造基础过滤条件（默认 AND 连接，非 expression 来源）
     *
     * @param field    数据库列名（下划线格式）
     * @param operator 操作符代码，见 {@link FilterOperatorEnum}
     * @param value    过滤值
     */
    public Filter(String field, String operator, String value) {
        this.field = field;
        this.operator = operator;
        this.value = value;
    }

    /**
     * 功能说明：构造指定逻辑连接类型的过滤条件
     *
     * @param field     数据库列名
     * @param operator  操作符代码
     * @param value     过滤值
     * @param logicType 与前一条件的逻辑关系
     */
    public Filter(String field, String operator, String value, LogicType logicType) {
        this(field, operator, value);
        this.logicType = logicType;
    }

    /**
     * 功能说明：构造完整过滤条件（含来源标记）
     *
     * @param field          数据库列名
     * @param operator       操作符代码
     * @param value          过滤值
     * @param logicType      与前一条件的逻辑关系
     * @param fromExpression 是否来自 whereExpression 解析
     */
    public Filter(String field, String operator, String value, LogicType logicType, boolean fromExpression) {
        this(field, operator, value, logicType);
        this.fromExpression = fromExpression;
    }

    /**
     * 功能说明：判断是否为 {@code in} 操作符
     *
     * @return {@code true} 表示为 IN 查询
     */
    public boolean isIn() { return "in".equals(operator); }

    /**
     * 功能说明：判断是否为 {@code between} 操作符
     *
     * @return {@code true} 表示为范围查询
     */
    public boolean isBetween() { return "between".equals(operator); }

    /**
     * 功能说明：判断是否为 {@code is_null} 操作符
     *
     * @return {@code true} 表示为 IS NULL 查询
     */
    public boolean isNull() { return "is_null".equals(operator); }

    /**
     * 功能说明：判断是否为 {@code is_not_null} 操作符
     *
     * @return {@code true} 表示为 IS NOT NULL 查询
     */
    public boolean isNotNull() { return "is_not_null".equals(operator); }

    /**
     * 功能说明：将 {@code in} 操作符的逗号分隔 value 拆分为列表
     *
     * @return 拆分后的字符串列表；{@code value} 为 {@code null} 时返回空列表
     */
    public List<String> getInValues() {
        if (value == null) { return List.of(); }
        return Arrays.asList(value.split(","));
    }

    /**
     * 功能说明：将 {@code between} 操作符的 {@code min,max} value 拆分为两元素数组
     *
     * @return 长度为 2 的数组，{@code [0]} 为下界，{@code [1]} 为上界
     */
    public String[] getBetweenValues() {
        if (value == null) { return new String[]{null, null}; }
        String[] parts = value.split(",", 2);
        return parts.length == 2 ? parts : new String[]{parts[0], null};
    }

    /**
     * 功能说明：返回 {@code between} 操作符的下界值
     *
     * @return 下界字符串，可为 {@code null}
     */
    public String getBetweenMin() { return getBetweenValues()[0]; }

    /**
     * 功能说明：返回 {@code between} 操作符的上界值
     *
     * @return 上界字符串，可为 {@code null}
     */
    public String getBetweenMax() { return getBetweenValues()[1]; }
}
