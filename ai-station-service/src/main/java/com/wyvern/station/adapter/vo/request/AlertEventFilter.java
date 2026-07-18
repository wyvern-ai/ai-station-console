package com.wyvern.station.adapter.vo.request;

import com.wyvern.station.infrastructure.annotation.FormProperty;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 功能说明：告警事件过滤器
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(description = "告警事件过滤器")
public class AlertEventFilter {

    @FormProperty("status_eq")
    @Parameter(name = "status_eq", description = "状态精确匹配：firing / resolved")
    private String statusEq;

    @FormProperty("level_eq")
    @Parameter(name = "level_eq", description = "告警级别精确匹配：high / medium / low")
    private String levelEq;

    @FormProperty("rule_id_eq")
    @Parameter(name = "rule_id_eq", description = "规则 ID 精确匹配")
    private String ruleIdEq;

    @Schema(description = "复杂条件表达式")
    private String whereExpression;
}
