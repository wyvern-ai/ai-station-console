package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Map;

/**
 * 功能说明：节点信息及资源指标响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "NodeInfoResponse", description = "K8s 节点信息及资源指标")
public class NodeInfoResponse {

    @Schema(description = "节点名称")
    private String name;

    @Schema(description = "节点状态：Ready / NotReady / Unknown")
    private String status;

    @Schema(description = "节点总资源容量（cpu / memory 等）")
    private Map<String, String> capacity;

    @Schema(description = "节点可分配资源（cpu / memory 等）")
    private Map<String, String> allocatable;

    @Schema(description = "节点创建时间")
    private String creationTime;

    @Schema(description = "节点标签")
    private Map<String, String> labels;

    @Schema(description = "当前 CPU 使用量，来自 Metrics Server，未安装时为空")
    private String cpuUsage;

    @Schema(description = "当前内存使用量，来自 Metrics Server，未安装时为空")
    private String memoryUsage;
}
