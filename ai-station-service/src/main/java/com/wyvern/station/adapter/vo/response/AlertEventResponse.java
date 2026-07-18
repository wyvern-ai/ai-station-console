package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 功能说明：告警事件响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "AlertEventResponse", description = "告警事件信息")
public class AlertEventResponse {

    @Schema(description = "主键 ID")
    private Long id;

    @Schema(description = "触发的规则 ID")
    private Long ruleId;

    @Schema(description = "规则名称")
    private String ruleName;

    @Schema(description = "告警级别")
    private String level;

    @Schema(description = "告警级别中文名称")
    private String levelDisplayName;

    @Schema(description = "告警目标名称")
    private String targetName;

    @Schema(description = "告警目标类型")
    private String targetType;

    @Schema(description = "命名空间")
    private String namespace;

    @Schema(description = "告警内容")
    private String message;

    @Schema(description = "状态：firing / resolved")
    private String status;

    @Schema(description = "告警触发时间")
    private Date firedAt;

    @Schema(description = "告警恢复时间")
    private Date resolvedAt;

    @Schema(description = "创建时间")
    private Date createdAt;
}
