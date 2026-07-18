package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 功能说明：部署管理筛选元数据响应 VO。
 *
 * <p>前端通过此 VO 获取部署状态的可选枚举列表，无需在前端硬编码 code → displayName 的映射关系。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Data
@Schema(name = "DeploymentMetaResponse", description = "部署管理筛选元数据")
public class DeploymentMetaResponse {

    @Schema(description = "部署状态列表")
    private List<EnumOptionResponse> statuses;
}
