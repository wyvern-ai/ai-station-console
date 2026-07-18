package com.wyvern.station.infrastructure.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 功能说明：标注在 XxxFilter 字段上，指定该字段对应的 URL 查询参数名
 * <p>URL 参数命名约定为下划线格式：{@code {field}_{operator}}，示例：
 * <pre>{@code
 * @FormProperty("name_like")      private String nameLike;
 * @FormProperty("status_eq")      private String statusEq;
 * @FormProperty("created_at_gte") private String createdAtGte;
 * }</pre>
 * </p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface FormProperty {

    /**
     * 功能说明：对应的 URL 查询参数名，格式为 {@code {field}_{operator}}
     *
     * @return URL 参数名，例如 {@code "name_like"}
     */
    String value();
}
