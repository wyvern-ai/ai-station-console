package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.ClusterUpsertRequest;
import com.wyvern.station.adapter.vo.response.ActiveClusterStatusResponse;
import com.wyvern.station.adapter.vo.response.ClusterResponse;
import com.wyvern.station.app.service.K8sClusterService;
import com.wyvern.station.infrastructure.annotation.AuditLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：K8s 多集群管理接口
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
@Tag(name = "集群连接", description = "多 K3s/K8s 集群注册、激活切换、连通性测试")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/system/clusters")
public class ClusterController {

    private final K8sClusterService clusterService;

    @Operation(summary = "查询已注册集群列表")
    @GetMapping
    public ResponseEntity<List<ClusterResponse>> listClusters() {
        return ResponseEntity.ok(clusterService.listClusters());
    }

    @Operation(summary = "查询当前活跃集群状态",
            description = "返回活跃集群的名称、API 地址、命名空间、连接状态；供顶栏 Tag、监控总览等使用")
    @GetMapping("/active")
    public ResponseEntity<ActiveClusterStatusResponse> getActiveStatus() {
        return ResponseEntity.ok(clusterService.getActiveStatus());
    }

    @AuditLog(operation = "CLUSTER_CREATE", targetType = "K8sCluster")
    @Operation(summary = "新增集群",
            description = "后端会先做一次连通性校验，通过后才落库；若当前无活跃集群，将自动激活为活跃集群")
    @PostMapping
    public ResponseEntity<ClusterResponse> createCluster(@Valid @RequestBody ClusterUpsertRequest request) {
        return ResponseEntity.ok(clusterService.createCluster(request));
    }

    @AuditLog(operation = "CLUSTER_UPDATE", targetType = "K8sCluster")
    @Operation(summary = "修改集群参数",
            description = "若该集群是当前活跃集群，将使用新参数重建客户端并关闭旧连接上的 Pod Exec/Log WebSocket 会话")
    @PutMapping("/{id}")
    public ResponseEntity<ClusterResponse> updateCluster(
            @Parameter(description = "集群主键") @PathVariable Long id,
            @Valid @RequestBody ClusterUpsertRequest request) {
        return ResponseEntity.ok(clusterService.updateCluster(id, request));
    }

    @AuditLog(operation = "DELETE", targetType = "K8sCluster")
    @Operation(summary = "删除集群",
            description = "若删除的是活跃集群，控制台将进入离线模式，需再激活其他集群")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCluster(
            @Parameter(description = "集群主键") @PathVariable Long id) {
        clusterService.deleteCluster(id);
        return ResponseEntity.noContent().build();
    }

    @AuditLog(operation = "CLUSTER_ACTIVATE", targetType = "K8sCluster")
    @Operation(summary = "切换活跃集群",
            description = "切换后会关闭原集群的 Pod Exec/Log WebSocket 会话，前端需重新打开终端/日志页")
    @PostMapping("/{id}/activate")
    public ResponseEntity<ActiveClusterStatusResponse> activate(
            @Parameter(description = "目标集群主键") @PathVariable Long id) {
        return ResponseEntity.ok(clusterService.activateCluster(id));
    }

    @AuditLog(operation = "DISCONNECT", targetType = "K8sCluster")
    @Operation(summary = "断开活跃集群",
            description = "仅关闭与集群的客户端会话，不删除集群配置；适用于临时离线维护场景")
    @DeleteMapping("/active/connection")
    public ResponseEntity<ActiveClusterStatusResponse> disconnectActive() {
        return ResponseEntity.ok(clusterService.disconnectActiveCluster());
    }

    @AuditLog(operation = "RECONNECT", targetType = "K8sCluster")
    @Operation(summary = "重连活跃集群",
            description = "使用已保存参数为活跃集群重建客户端会话")
    @PostMapping("/active/reconnect")
    public ResponseEntity<ActiveClusterStatusResponse> reconnectActive() {
        return ResponseEntity.ok(clusterService.reconnectActiveCluster());
    }

    @Operation(summary = "测试指定集群连通性",
            description = "不落库、不切换活跃集群；用于用户在编辑参数前确认连通性")
    @PostMapping("/{id}/test")
    public ResponseEntity<Map<String, String>> test(
            @Parameter(description = "集群主键") @PathVariable Long id) {
        String version = clusterService.testCluster(id);
        return ResponseEntity.ok(Map.of("k8sVersion", version));
    }
}
