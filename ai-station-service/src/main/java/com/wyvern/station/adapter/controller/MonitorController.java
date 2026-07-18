package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.response.GpuNodeResponse;
import com.wyvern.station.adapter.vo.response.MonitorOverviewResponse;
import com.wyvern.station.adapter.vo.response.PodStatusResponse;
import com.wyvern.station.app.service.MonitorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 功能说明：监控数据接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Tag(name = "监控数据", description = "集群节点、Pod 资源指标和监控总览")
@Validated
@RestController
@RequiredArgsConstructor
public class MonitorController {

    private final MonitorService monitorService;

    /**
     * 功能说明：获取监控总览（Dashboard 首页数据）
     *
     * @return 监控总览 VO
     */
    @Operation(summary = "获取监控总览", description = "包含部署统计、节点状态、Pod 状态、活跃告警数")
    @GetMapping("/api/v1/monitor/overview")
    public ResponseEntity<MonitorOverviewResponse> getOverview() {
        return ResponseEntity.ok(monitorService.getOverview());
    }

    /**
     * 功能说明：获取 Pod 状态和资源指标
     *
     * @param namespace 命名空间，不传则查所有命名空间
     * @return Pod 状态列表
     */
    @Operation(summary = "获取 Pod 状态和资源指标")
    @GetMapping("/api/v1/monitor/pods")
    public ResponseEntity<List<PodStatusResponse>> listPodMetrics(
            @Parameter(description = "命名空间，符合 RFC 1123 DNS Label 规范，不传则查所有命名空间")
            @Pattern(regexp = "^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$",
                     message = "命名空间格式不合法，须符合 RFC 1123 DNS Label 规范")
            @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(monitorService.listPodMetrics(namespace));
    }

    /**
     * 功能说明：获取 GPU 节点信息及 GPU 温度（需已安装 DCGM Exporter）
     *
     * @return GPU 节点信息列表（含 gpuTotal、gpuMaxTempCelsius 等字段）
     */
    @Operation(summary = "获取 GPU 节点资源指标", description = "返回集群中 GPU 节点数量、GPU 总量及温度（DCGM Exporter 采集）")
    @GetMapping("/api/v1/monitor/gpu")
    public ResponseEntity<List<GpuNodeResponse>> listGpuMetrics() {
        return ResponseEntity.ok(monitorService.listGpuMetrics());
    }
}
