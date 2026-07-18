package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 功能说明：告警模块筛选元数据响应 VO。
 *
 * <p>前端通过此 VO 获取告警级别与规则类型的可选枚举列表，无需在前端硬编码 code → displayName 的映射关系。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Data
@Schema(name = "AlertMetaResponse", description = "告警模块筛选元数据")
public class AlertMetaResponse {

    @Schema(description = "告警级别列表")
    private List<EnumOptionResponse> levels;

    @Schema(description = "告警规则类型列表")
    private List<EnumOptionResponse> ruleTypes;
}
