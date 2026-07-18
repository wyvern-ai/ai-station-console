package com.wyvern.station.infrastructure.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 功能说明：标记 Response VO 中需要自动注入用户显示名称的字段
 * <p>被标记的 {@code String} 字段会在响应返回前由
 * {@code UserNameResponseAdvice} 自动填充，填充值来源于 {@link #sourceField()}
 * 所指定的同对象字段（通常为 userId），通过 {@link com.wyvern.station.common.utils.UserContext}
 * 解析为用户昵称；鉴权服务未接入时回退为 userId 原始值</p>
 *
 * <p>使用示例：</p>
 * <pre>{@code
 * // sourceField 指向同 VO 中存放 userId 的字段名
 * @ResolveUserName(sourceField = "createdBy")
 * private String createdName;
 * }</pre>
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ResolveUserName {

    /**
     * 功能说明：同一 VO 对象中存放 userId 的字段名，用于查找待解析的用户标识
     *
     * @return userId 来源字段名，例如 {@code "createdBy"}
     */
    String sourceField();
}
