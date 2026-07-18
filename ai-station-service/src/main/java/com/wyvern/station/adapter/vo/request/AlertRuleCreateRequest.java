package com.wyvern.station.adapter.vo.request;

import com.wyvern.station.common.enumeration.AlertLevelEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 功能说明：创建告警规则请求参数
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "AlertRuleCreateRequest", description = "创建告警规则请求")
public class AlertRuleCreateRequest {

    @NotBlank(message = "ALERT.1001")
    @Schema(description = "规则名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @NotBlank(message = "ALERT.1002")
    @Schema(description = "规则类型：OOM_KILLED/RESTART_LIMIT/MEMORY_HIGH/POD_PENDING/NODE_NOT_READY/GPU_TEMP_HIGH/JOB_FAILED",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String ruleType;

    @Schema(description = "告警级别：high/medium/low，默认 medium")
    private String level = AlertLevelEnum.MEDIUM.getCode();

    @Schema(description = "触发阈值（百分比或次数），某些规则类型不需要")
    private BigDecimal threshold;

    @Schema(description = "持续触发秒数才告警，默认 300")
    private Integer durationSec = 300;

    @Schema(description = "是否启用，默认 true")
    private Boolean enabled = true;

    @Schema(description = "规则描述")
    private String description;
}
