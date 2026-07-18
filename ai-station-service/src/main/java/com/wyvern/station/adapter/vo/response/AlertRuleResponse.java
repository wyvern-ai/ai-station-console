package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 功能说明：告警规则响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "AlertRuleResponse", description = "告警规则信息")
public class AlertRuleResponse {

    @Schema(description = "主键 ID")
    private Long id;

    @Schema(description = "规则名称")
    private String name;

    @Schema(description = "规则类型")
    private String ruleType;

    @Schema(description = "规则类型中文名称")
    private String ruleTypeDisplayName;

    @Schema(description = "告警级别")
    private String level;

    @Schema(description = "告警级别中文名称")
    private String levelDisplayName;

    @Schema(description = "触发阈值")
    private BigDecimal threshold;

    @Schema(description = "持续触发秒数")
    private Integer durationSec;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "规则描述")
    private String description;

    @Schema(description = "创建时间")
    private Date createdAt;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
