package com.wyvern.station.infrastructure.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 功能说明：操作审计日志注解，标注在 Controller 方法上。
 *
 * <p>被标注的方法执行后，由 {@code AuditLogAspect} 自动将操作信息写入 {@code audit_log} 表。
 * 切面会自动从 {@link com.wyvern.station.common.utils.UserContext} 获取操作人信息，
 * 从方法参数中提取目标 ID / 名称，从 {@code HttpServletRequest} 获取客户端 IP。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AuditLog {

    /**
     * 操作类型，大写下划线格式，如 {@code DEPLOY}、{@code DELETE}、{@code RESTART}。
     *
     * @return 操作类型字符串
     */
    String operation();

    /**
     * 操作对象类型，大驼峰格式，如 {@code Deployment}、{@code AppTemplate}。
     *
     * @return 目标类型字符串
     */
    String targetType();

    /**
     * 是否在方法抛出异常时仍然记录失败审计日志，默认 {@code true}。
     *
     * @return 是否记录异常
     */
    boolean recordException() default true;
}
