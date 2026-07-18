package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 功能说明：审计日志筛选元数据响应 VO。
 *
 * <p>前端通过此 VO 获取操作对象类型与操作类型的可选枚举列表，
 * 无需在前端硬编码 code → displayName 的映射关系。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Data
@Schema(name = "AuditLogMetaResponse", description = "审计日志筛选元数据")
public class AuditLogMetaResponse {

    @Schema(description = "操作对象类型列表")
    private List<EnumOptionResponse> targetTypes;

    @Schema(description = "操作类型列表")
    private List<EnumOptionResponse> operations;
}
