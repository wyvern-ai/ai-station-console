package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Map;

/**
 * 功能说明：Pod 运行状态及资源使用响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "PodStatusResponse", description = "Pod 运行状态及资源使用")
public class PodStatusResponse {

    @Schema(description = "Pod 名称")
    private String name;

    @Schema(description = "命名空间")
    private String namespace;

    @Schema(description = "运行阶段：Pending / Running / Succeeded / Failed / Unknown")
    private String phase;

    @Schema(description = "容器总重启次数")
    private int restartCount;

    @Schema(description = "Pod 标签")
    private Map<String, String> labels;

    @Schema(description = "所在节点名")
    private String nodeName;

    @Schema(description = "CPU 使用量，来自 Metrics Server，未安装时为空")
    private String cpuUsage;

    @Schema(description = "内存使用量，来自 Metrics Server，未安装时为空")
    private String memoryUsage;

    @Schema(description = "CPU Limit 总和（所有容器求和），格式与 cpuUsage 一致（毫核 m），无 Limit 时为空")
    private String cpuLimit;

    @Schema(description = "内存 Limit 总和（所有容器求和），格式与 memoryUsage 一致（Ki），无 Limit 时为空")
    private String memoryLimit;

    @Schema(description = "GPU 请求总数（含 nvidia.com/gpu、ascend.com/gpu 等），未请求 GPU 时为 null")
    private Integer gpuCount;
}
