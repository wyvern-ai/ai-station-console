package com.wyvern.station.adapter.vo.request;

import com.wyvern.station.infrastructure.annotation.FormProperty;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 功能说明：审计日志过滤器
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(description = "审计日志过滤器")
public class AuditLogFilter {

    @FormProperty("target_type_eq")
    @Parameter(name = "target_type_eq", description = "操作对象类型精确匹配，如 Deployment")
    @Pattern(regexp = "^[A-Za-z][A-Za-z0-9]{0,63}$", message = "操作对象类型只允许字母和数字，长度 1-64")
    private String targetTypeEq;

    @FormProperty("operation_eq")
    @Parameter(name = "operation_eq", description = "操作类型精确匹配，如 DEPLOY")
    @Pattern(regexp = "^[A-Z][A-Z0-9_]{0,63}$", message = "操作类型只允许大写字母、数字和下划线，长度 1-64")
    private String operationEq;

    @Schema(description = "复杂条件表达式")
    private String whereExpression;
}
