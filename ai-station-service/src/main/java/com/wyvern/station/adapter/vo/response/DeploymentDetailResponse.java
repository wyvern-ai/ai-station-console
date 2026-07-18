package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 功能说明：部署实例详情响应 VO（含配置快照和资源清单）
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(name = "DeploymentDetailResponse", description = "部署实例详情")
public class DeploymentDetailResponse extends DeploymentResponse {

    @Schema(description = "部署配置快照 JSON（表单提交的完整参数）")
    private String configJson;

    @Schema(description = "生成的 K8s 资源 YAML/JSON 列表")
    private String resourceJson;
}
