package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.response.WorkloadResponse;
import com.wyvern.station.app.service.WorkloadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：K8s 集群工作负载只读查询接口
 *
 * <p>直接从 K8s API 实时查询 Deployment / StatefulSet / Job，不依赖本系统数据库，
 * 用于展示接入集群上的现有工作负载（含非本系统管理的资源）。</p>
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
@Tag(name = "集群工作负载", description = "直接从 K8s 实时查询工作负载（只读）")
@Validated
@RestController
@RequiredArgsConstructor
public class WorkloadController {

    private final WorkloadService workloadService;

    /**
     * 功能说明：列出集群工作负载（Deployment / StatefulSet / Job）
     *
     * @param namespace 命名空间，不传则查询所有命名空间
     * @return 工作负载列表（按创建时间倒序）
     */
    @Operation(
            summary = "列出集群工作负载",
            description = "直接从 K8s 查询 Deployment / StatefulSet / Job，不传 namespace 则查全部命名空间")
    @GetMapping("/api/v1/workloads")
    public ResponseEntity<List<WorkloadResponse>> listWorkloads(
            @Parameter(description = "命名空间，符合 RFC 1123 DNS Label 规范，不传则查所有命名空间")
            @Pattern(regexp = "^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$",
                     message = "命名空间格式不合法，须符合 RFC 1123 DNS Label 规范")
            @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(workloadService.listWorkloads(namespace));
    }

    /**
     * 功能说明：列出指定工作负载下的 Pod 简要信息
     *
     * @param namespace 命名空间
     * @param kind      工作负载类型：Deployment / StatefulSet / Job
     * @param name      工作负载名称
     * @return Pod 列表（含 name、phase、containers）
     */
    @Operation(summary = "列出工作负载下的 Pod", description = "返回各 Pod 名称、状态及容器名列表")
    @GetMapping("/api/v1/workloads/pods")
    public ResponseEntity<List<Map<String, Object>>> listPodsForWorkload(
            @Parameter(description = "命名空间") @NotBlank @RequestParam String namespace,
            @Parameter(description = "工作负载类型：Deployment / StatefulSet / Job") @NotBlank @RequestParam String kind,
            @Parameter(description = "工作负载名称") @NotBlank @RequestParam String name) {
        return ResponseEntity.ok(workloadService.listPodsForWorkload(namespace, kind, name));
    }

    /**
     * 功能说明：获取指定 Pod 容器的最近日志（一次性拉取，无需长连接）
     *
     * @param namespace 命名空间
     * @param pod       Pod 名称
     * @param container 容器名称（可选，不传取第一个容器）
     * @param tail      返回日志行数，默认 200，最大 2000
     * @return 日志文本
     */
    @Operation(summary = "获取 Pod 日志（一次性）", description = "返回指定 Pod 容器的最近 tail 行日志")
    @GetMapping("/api/v1/workloads/pods/logs")
    public ResponseEntity<String> getPodLogs(
            @Parameter(description = "命名空间") @NotBlank @RequestParam String namespace,
            @Parameter(description = "Pod 名称") @NotBlank @RequestParam String pod,
            @Parameter(description = "容器名称，不传取第一个容器") @RequestParam(required = false) String container,
            @Parameter(description = "返回行数，默认 200") @Min(1) @Max(2000)
            @RequestParam(defaultValue = "200") int tail) {
        return ResponseEntity.ok(workloadService.getPodLogs(namespace, pod, container, tail));
    }

    /**
     * 功能说明：SSE 流式日志——先回放历史行，再持续推送新日志
     *
     * <p>使用 Server-Sent Events 协议：客户端通过 {@code EventSource} 连接，
     * 先收到 {@code tail} 行历史日志，随后实时接收新产生的日志行，直到 Pod 终止或客户端断连。</p>
     *
     * @param namespace 命名空间
     * @param pod       Pod 名称
     * @param container 容器名称（可选，不传取第一个容器）
     * @param tail      历史回放行数，默认 300，最大 2000
     * @return SseEmitter，持续推送日志行
     */
    @Operation(summary = "SSE 流式 Pod 日志", description = "先推送历史日志再实时跟踪，客户端使用 EventSource 连接")
    @GetMapping(value = "/api/v1/workloads/pods/logs/stream", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter streamPodLogs(
            @Parameter(description = "命名空间") @NotBlank @RequestParam String namespace,
            @Parameter(description = "Pod 名称") @NotBlank @RequestParam String pod,
            @Parameter(description = "容器名称，不传取第一个容器") @RequestParam(required = false) String container,
            @Parameter(description = "历史回放行数，默认 300") @Min(1) @Max(2000)
            @RequestParam(defaultValue = "300") int tail) {
        return workloadService.streamPodLogs(namespace, pod, container, tail);
    }
}
