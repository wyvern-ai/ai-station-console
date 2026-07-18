package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 功能说明：GPU 节点信息及温度响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "GpuNodeResponse", description = "GPU 节点信息及指标")
public class GpuNodeResponse {

    @Schema(description = "节点名称")
    private String name;

    @Schema(description = "节点 GPU 总量")
    private Integer gpuTotal;

    @Schema(description = "GPU 可分配数量")
    private Integer gpuAllocatable;

    @Schema(description = "GPU 最高温度（摄氏度），未安装 DCGM Exporter 时为 -1")
    private double gpuMaxTempCelsius;
}
