package com.wyvern.station.adapter.controller;

import com.wyvern.station.app.service.ClusterResourceService;
import com.wyvern.station.infrastructure.annotation.AuditLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：K8s 集群资源只读查询（PVC / Service / Event / ConfigMap）
 *
 * <p>所有接口均直接从 K8s API 实时查询，不依赖本系统数据库，
 * 用于在集群管理页面展示集群中现有的基础资源。</p>
 *
 * @author wyvern
 * @since 2026-04-02
 * @version 1.0
 */
@Tag(name = "集群资源", description = "PVC / Service / Event / ConfigMap 只读查询")
@Validated
@RestController
@RequiredArgsConstructor
public class ClusterResourceController {

    private final ClusterResourceService clusterResourceService;

    @Operation(summary = "列出 PVC", description = "查询 PersistentVolumeClaim 列表，不传 namespace 则查所有命名空间")
    @GetMapping("/api/v1/cluster/pvcs")
    public ResponseEntity<List<Map<String, Object>>> listPVCs(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(clusterResourceService.listPVCs(namespace));
    }

    @Operation(summary = "列出 Service", description = "查询 Service 列表，不传 namespace 则查所有命名空间")
    @GetMapping("/api/v1/cluster/services")
    public ResponseEntity<List<Map<String, Object>>> listServices(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(clusterResourceService.listServices(namespace));
    }

    @Operation(summary = "列出集群事件", description = "最多返回 500 条，按最后发生时间倒序，不传参数则查所有命名空间和所有类型")
    @GetMapping("/api/v1/cluster/events")
    public ResponseEntity<List<Map<String, Object>>> listEvents(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace,
            @Parameter(description = "事件类型：Warning / Normal，不传则不过滤") @RequestParam(required = false) String type) {
        return ResponseEntity.ok(clusterResourceService.listEvents(namespace, type));
    }

    @Operation(summary = "列出 ConfigMap", description = "只返回元数据和 key 列表，不返回 value 内容，不传 namespace 则查所有命名空间")
    @GetMapping("/api/v1/cluster/configmaps")
    public ResponseEntity<List<Map<String, Object>>> listConfigMaps(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(clusterResourceService.listConfigMaps(namespace));
    }

    @Operation(summary = "列出 Secret", description = "只返回元数据和 key 名列表，不返回 value 内容（安全原因），不传 namespace 则查所有命名空间")
    @GetMapping("/api/v1/cluster/secrets")
    public ResponseEntity<List<Map<String, Object>>> listSecrets(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(clusterResourceService.listSecrets(namespace));
    }

    @Operation(summary = "获取 ConfigMap 完整数据", description = "返回指定 ConfigMap 的 data 键值对，供查看和编辑使用")
    @GetMapping("/api/v1/cluster/configmaps/{namespace}/{name}")
    public ResponseEntity<Map<String, Object>> getConfigMapData(
            @Parameter(description = "命名空间") @NotBlank @PathVariable String namespace,
            @Parameter(description = "ConfigMap 名称") @NotBlank @PathVariable String name) {
        return ResponseEntity.ok(clusterResourceService.getConfigMapData(namespace, name));
    }

    @AuditLog(operation = "UPDATE", targetType = "ConfigMap")
    @Operation(summary = "更新 ConfigMap", description = "全量替换 ConfigMap 的 data，传入空对象 {} 则清空所有数据")
    @PutMapping("/api/v1/cluster/configmaps/{namespace}/{name}")
    public ResponseEntity<Map<String, String>> updateConfigMap(
            @Parameter(description = "命名空间") @NotBlank @PathVariable String namespace,
            @Parameter(description = "ConfigMap 名称") @NotBlank @PathVariable String name,
            @RequestBody(required = false) Map<String, String> data) {
        clusterResourceService.updateConfigMap(namespace, name, data);
        return ResponseEntity.ok(Map.of("message", "ConfigMap " + namespace + "/" + name + " 已更新"));
    }

    @Operation(summary = "列出 Ingress", description = "查询 Ingress 列表，不传 namespace 则查所有命名空间")
    @GetMapping("/api/v1/cluster/ingresses")
    public ResponseEntity<List<Map<String, Object>>> listIngresses(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(clusterResourceService.listIngresses(namespace));
    }

    @Operation(summary = "列出 StorageClass", description = "查询集群级 StorageClass 列表")
    @GetMapping("/api/v1/cluster/storageclasses")
    public ResponseEntity<List<Map<String, Object>>> listStorageClasses() {
        return ResponseEntity.ok(clusterResourceService.listStorageClasses());
    }

    @Operation(summary = "列出 Pod", description = "查询 Pod 列表，不传 namespace 则查所有命名空间")
    @GetMapping("/api/v1/cluster/pods")
    public ResponseEntity<List<Map<String, Object>>> listPods(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(clusterResourceService.listPods(namespace));
    }

    @AuditLog(operation = "DELETE", targetType = "Pod")
    @Operation(summary = "删除 Pod", description = "删除指定 Pod（用于强制重启）")
    @DeleteMapping("/api/v1/cluster/pods/{namespace}/{name}")
    public ResponseEntity<Map<String, String>> deletePod(
            @Parameter(description = "命名空间") @NotBlank @PathVariable String namespace,
            @Parameter(description = "Pod 名称") @NotBlank @PathVariable String name) {
        clusterResourceService.deletePod(namespace, name);
        return ResponseEntity.ok(Map.of("message", "Pod " + namespace + "/" + name + " 已删除"));
    }

    @AuditLog(operation = "DELETE", targetType = "Deployment")
    @Operation(summary = "删除 Deployment")
    @DeleteMapping("/api/v1/cluster/deployments/{namespace}/{name}")
    public ResponseEntity<Map<String, String>> deleteDeployment(
            @Parameter(description = "命名空间") @NotBlank @PathVariable String namespace,
            @Parameter(description = "Deployment 名称") @NotBlank @PathVariable String name) {
        clusterResourceService.deleteDeployment(namespace, name);
        return ResponseEntity.ok(Map.of("message", "Deployment " + namespace + "/" + name + " 已删除"));
    }

    @AuditLog(operation = "DELETE", targetType = "StatefulSet")
    @Operation(summary = "删除 StatefulSet")
    @DeleteMapping("/api/v1/cluster/statefulsets/{namespace}/{name}")
    public ResponseEntity<Map<String, String>> deleteStatefulSet(
            @Parameter(description = "命名空间") @NotBlank @PathVariable String namespace,
            @Parameter(description = "StatefulSet 名称") @NotBlank @PathVariable String name) {
        clusterResourceService.deleteStatefulSet(namespace, name);
        return ResponseEntity.ok(Map.of("message", "StatefulSet " + namespace + "/" + name + " 已删除"));
    }

    @AuditLog(operation = "DELETE", targetType = "DaemonSet")
    @Operation(summary = "删除 DaemonSet")
    @DeleteMapping("/api/v1/cluster/daemonsets/{namespace}/{name}")
    public ResponseEntity<Map<String, String>> deleteDaemonSet(
            @Parameter(description = "命名空间") @NotBlank @PathVariable String namespace,
            @Parameter(description = "DaemonSet 名称") @NotBlank @PathVariable String name) {
        clusterResourceService.deleteDaemonSet(namespace, name);
        return ResponseEntity.ok(Map.of("message", "DaemonSet " + namespace + "/" + name + " 已删除"));
    }

    @AuditLog(operation = "DELETE", targetType = "ReplicaSet")
    @Operation(summary = "删除 ReplicaSet")
    @DeleteMapping("/api/v1/cluster/replicasets/{namespace}/{name}")
    public ResponseEntity<Map<String, String>> deleteReplicaSet(
            @Parameter(description = "命名空间") @NotBlank @PathVariable String namespace,
            @Parameter(description = "ReplicaSet 名称") @NotBlank @PathVariable String name) {
        clusterResourceService.deleteReplicaSet(namespace, name);
        return ResponseEntity.ok(Map.of("message", "ReplicaSet " + namespace + "/" + name + " 已删除"));
    }

    @AuditLog(operation = "DELETE", targetType = "Job")
    @Operation(summary = "删除 Job")
    @DeleteMapping("/api/v1/cluster/jobs/{namespace}/{name}")
    public ResponseEntity<Map<String, String>> deleteJob(
            @Parameter(description = "命名空间") @NotBlank @PathVariable String namespace,
            @Parameter(description = "Job 名称") @NotBlank @PathVariable String name) {
        clusterResourceService.deleteJob(namespace, name);
        return ResponseEntity.ok(Map.of("message", "Job " + namespace + "/" + name + " 已删除"));
    }

    @AuditLog(operation = "DELETE", targetType = "CronJob")
    @Operation(summary = "删除 CronJob")
    @DeleteMapping("/api/v1/cluster/cronjobs/{namespace}/{name}")
    public ResponseEntity<Map<String, String>> deleteCronJob(
            @Parameter(description = "命名空间") @NotBlank @PathVariable String namespace,
            @Parameter(description = "CronJob 名称") @NotBlank @PathVariable String name) {
        clusterResourceService.deleteCronJob(namespace, name);
        return ResponseEntity.ok(Map.of("message", "CronJob " + namespace + "/" + name + " 已删除"));
    }

    @Operation(summary = "列出 DaemonSet", description = "查询 DaemonSet 列表，不传 namespace 则查所有命名空间")
    @GetMapping("/api/v1/cluster/daemonsets")
    public ResponseEntity<List<Map<String, Object>>> listDaemonSets(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(clusterResourceService.listDaemonSets(namespace));
    }

    @Operation(summary = "列出 ReplicaSet", description = "查询 ReplicaSet 列表，不传 namespace 则查所有命名空间")
    @GetMapping("/api/v1/cluster/replicasets")
    public ResponseEntity<List<Map<String, Object>>> listReplicaSets(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(clusterResourceService.listReplicaSets(namespace));
    }

    @Operation(summary = "列出 CronJob", description = "查询 CronJob 列表，不传 namespace 则查所有命名空间")
    @GetMapping("/api/v1/cluster/cronjobs")
    public ResponseEntity<List<Map<String, Object>>> listCronJobs(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(clusterResourceService.listCronJobs(namespace));
    }

    @Operation(summary = "列出 PersistentVolume", description = "查询集群级 PV 列表")
    @GetMapping("/api/v1/cluster/pvs")
    public ResponseEntity<List<Map<String, Object>>> listPVs() {
        return ResponseEntity.ok(clusterResourceService.listPVs());
    }

    @Operation(summary = "列出 Endpoints", description = "查询 Endpoints 列表，不传 namespace 则查所有命名空间")
    @GetMapping("/api/v1/cluster/endpoints")
    public ResponseEntity<List<Map<String, Object>>> listEndpoints(
            @Parameter(description = "命名空间，不传则查所有") @RequestParam(required = false) String namespace) {
        return ResponseEntity.ok(clusterResourceService.listEndpoints(namespace));
    }

    @Operation(summary = "获取资源 YAML", description = "获取任意 K8s 资源的 YAML 表示")
    @GetMapping(value = "/api/v1/cluster/yaml", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> getResourceYaml(
            @Parameter(description = "资源种类") @RequestParam String kind,
            @Parameter(description = "命名空间") @RequestParam(required = false, defaultValue = "") String namespace,
            @Parameter(description = "资源名称") @RequestParam String name) {
        return ResponseEntity.ok(clusterResourceService.getResourceYaml(kind, namespace, name));
    }

    @AuditLog(operation = "APPLY_YAML", targetType = "ClusterResource")
    @Operation(summary = "应用资源 YAML", description = "将 YAML 应用到集群（replace 语义）")
    @PostMapping(value = "/api/v1/cluster/yaml", consumes = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<Map<String, String>> applyResourceYaml(@RequestBody String yamlContent) {
        clusterResourceService.applyResourceYaml(yamlContent);
        return ResponseEntity.ok(Map.of("message", "YAML 已应用"));
    }
}
