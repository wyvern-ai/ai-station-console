package com.wyvern.station.common.filter;

import lombok.Getter;

/**
 * 功能说明：查询过滤器支持的操作符枚举
 * <p>操作符与 URL 参数后缀的对应关系：
 * <pre>
 *   eq / ne / gt / gte / lt / lte  等于/不等于/大于/大于等于/小于/小于等于
 *   like    field_like=value        SQL LIKE %value%
 *   ilike   field_ilike=value       忽略大小写 LIKE
 *   in      field_in=v1,v2,v3      IN 列表，逗号分隔
 *   not_in  field_not_in=v1,v2     NOT IN 列表，逗号分隔
 *   between field_between=min,max  范围查询，逗号分隔上下界
 *   is_null / is_not_null           IS NULL / IS NOT NULL
 * </pre>
 * </p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Getter
public enum FilterOperatorEnum {

    EQ("eq", "等于"),
    NE("ne", "不等于"),
    GT("gt", "大于"),
    GTE("gte", "大于等于"),
    LT("lt", "小于"),
    LTE("lte", "小于等于"),
    LIKE("like", "模糊匹配"),
    ILIKE("ilike", "忽略大小写模糊匹配"),
    IN("in", "包含"),
    NOT_IN("not_in", "不包含"),
    BETWEEN("between", "范围"),
    IS_NULL("is_null", "为空"),
    IS_NOT_NULL("is_not_null", "不为空");

    /**
     * URL 参数后缀中使用的操作符代码
     */
    private final String code;

    /**
     * 操作符中文描述
     */
    private final String description;

    FilterOperatorEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }
}
