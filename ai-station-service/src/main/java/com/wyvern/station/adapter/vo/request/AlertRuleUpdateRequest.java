package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 功能说明：更新告警规则请求参数
 *
 * <p>规则类型（ruleType）不允许修改，其余可编辑字段均在此 DTO 中。</p>
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
@Data
@Schema(name = "AlertRuleUpdateRequest", description = "更新告警规则请求")
public class AlertRuleUpdateRequest {

    @NotBlank(message = "ALERT.1001")
    @Schema(description = "规则名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(description = "告警级别：high/medium/low")
    private String level;

    @Schema(description = "触发阈值（百分比或次数），某些规则类型不需要")
    private BigDecimal threshold;

    @Schema(description = "持续触发秒数才告警")
    private Integer durationSec;

    @Schema(description = "规则描述")
    private String description;
}
