package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.response.ActiveClusterStatusResponse;
import com.wyvern.station.adapter.vo.response.GpuNodeResponse;
import com.wyvern.station.adapter.vo.response.MonitorOverviewResponse;
import com.wyvern.station.adapter.vo.response.NodeInfoResponse;
import com.wyvern.station.adapter.vo.response.PodStatusResponse;
import com.wyvern.station.adapter.vo.response.WorkloadResponse;
import com.wyvern.station.app.service.K8sClusterService;
import com.wyvern.station.app.service.MonitorService;
import com.wyvern.station.common.enumeration.DeploymentStatusEnum;
import com.wyvern.station.common.enumeration.InstanceTypeEnum;
import com.wyvern.station.common.enumeration.K8sConnectionStateEnum;
import com.wyvern.station.infrastructure.dao.AlertEventDaoService;
import com.wyvern.station.infrastructure.dao.DeploymentRecordDaoService;
import com.wyvern.station.infrastructure.k8s.GpuMetricsClient;
import com.wyvern.station.infrastructure.k8s.K8sClientFacade;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import com.wyvern.station.infrastructure.k8s.K8sMetricsClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 功能说明：监控服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorServiceImpl implements MonitorService {

    private final DeploymentRecordDaoService deploymentRecordDaoService;
    private final AlertEventDaoService alertEventDaoService;
    private final K8sMetricsClient k8sMetricsClient;
    private final GpuMetricsClient gpuMetricsClient;
    private final K8sClientFacade k8sClientFacade;
    private final K8sClusterService k8sClusterService;
    private final K8sClientHolder k8sClientHolder;

    @Override
    public MonitorOverviewResponse getOverview() {
        MonitorOverviewResponse overview = new MonitorOverviewResponse();
        ActiveClusterStatusResponse k8s = k8sClusterService.getActiveStatus();
        K8sConnectionStateEnum state = k8s.getConnectionState() != null ? k8s.getConnectionState()
                : (k8s.isConnected() ? K8sConnectionStateEnum.CONNECTED : K8sConnectionStateEnum.ERROR);
        overview.setK8sConnectionStateEnum(state);
        overview.setK8sConnected(state == K8sConnectionStateEnum.CONNECTED);
        overview.setK8sStoredConfigPresent(k8s.isAnyClusterRegistered());
        overview.setActiveClusterId(k8s.getActiveClusterId());
        overview.setActiveClusterName(k8s.getActiveClusterName());

        // 使用 DB 聚合计数，避免全量加载部署记录
        List<String> targetStatuses = List.of(
                DeploymentStatusEnum.RUNNING.getValue(), DeploymentStatusEnum.FAILED.getValue(),
                DeploymentStatusEnum.PENDING.getValue());
        Map<String, Long> statusCounts = deploymentRecordDaoService.countGroupByStatus(targetStatuses);

        overview.setTotalDeployments((int) deploymentRecordDaoService.countAll());
        overview.setServiceCount((int) deploymentRecordDaoService.countByInstanceTypeEnum(InstanceTypeEnum.SERVICE.getCode()));
        overview.setJobTaskCount((int) deploymentRecordDaoService.countByInstanceTypeEnum(InstanceTypeEnum.JOB_TASK.getCode()));
        overview.setRunningCount(statusCounts.getOrDefault(DeploymentStatusEnum.RUNNING.getValue(), 0L).intValue());
        overview.setFailedCount(statusCounts.getOrDefault(DeploymentStatusEnum.FAILED.getValue(), 0L).intValue());
        overview.setDeployingCount(statusCounts.getOrDefault(DeploymentStatusEnum.PENDING.getValue(), 0L).intValue());

        List<NodeInfoResponse> nodes = listNodes();
        overview.setNodes(nodes);
        overview.setTotalNodes(nodes.size());
        overview.setReadyNodes((int) nodes.stream()
                .filter(n -> "Ready".equals(n.getStatus())).count());

        overview.setPods(listPodMetrics(k8sClientHolder.getEffectiveNamespace()));
        overview.setActiveAlerts((int) alertEventDaoService.countFiring());

        // 集群工作负载统计（K3s 未连接时归零，不抛异常）
        if (k8sClientFacade.isConnected()) {
            List<WorkloadResponse> clusterWorkloads = k8sClientFacade.listWorkloads(null);
            overview.setClusterTotalWorkloads(clusterWorkloads.size());
            overview.setClusterRunningWorkloads((int) clusterWorkloads.stream()
                    .filter(w -> "Running".equals(w.getStatus()) || "Completed".equals(w.getStatus()))
                    .count());
            overview.setClusterFailedWorkloads((int) clusterWorkloads.stream()
                    .filter(w -> "Failed".equals(w.getStatus()))
                    .count());
        }

        return overview;
    }

    @Override
    public List<NodeInfoResponse> listNodes() {
        List<Map<String, Object>> rawNodes = k8sMetricsClient.listNodes();
        List<Map<String, Object>> rawMetrics;
        try {
            rawMetrics = k8sMetricsClient.listNodeMetrics();
        } catch (Exception e) {
            log.warn("[Monitor] K8s 节点指标查询失败，指标数据将缺失: {}", e.getMessage());
            rawMetrics = List.of();
        }

        Map<String, Map<String, Object>> metricsIndex = new HashMap<>();
        rawMetrics.forEach(m -> metricsIndex.put((String) m.get("name"), m));

        return rawNodes.stream().map(raw -> {
            NodeInfoResponse node = new NodeInfoResponse();
            node.setName((String) raw.get("name"));
            node.setStatus((String) raw.get("status"));
            node.setCreationTime((String) raw.get("creationTime"));
            @SuppressWarnings("unchecked")
            Map<String, String> capacity = (Map<String, String>) raw.get("capacity");
            node.setCapacity(capacity);
            @SuppressWarnings("unchecked")
            Map<String, String> allocatable = (Map<String, String>) raw.get("allocatable");
            node.setAllocatable(allocatable);
            @SuppressWarnings("unchecked")
            Map<String, String> labels = (Map<String, String>) raw.get("labels");
            node.setLabels(labels);

            Map<String, Object> metrics = metricsIndex.get(node.getName());
            if (metrics != null) {
                node.setCpuUsage((String) metrics.get("cpuUsage"));
                node.setMemoryUsage((String) metrics.get("memoryUsage"));
            }
            return node;
        }).collect(Collectors.toList());
    }

    @Override
    public List<PodStatusResponse> listPodMetrics(String namespace) {
        List<Map<String, Object>> rawPods = k8sMetricsClient.listPodStatus(namespace);
        List<Map<String, Object>> rawMetrics;
        try {
            rawMetrics = k8sMetricsClient.listPodMetrics(namespace);
        } catch (Exception e) {
            log.warn("[Monitor] K8s Pod 指标查询失败，指标数据将缺失: {}", e.getMessage());
            rawMetrics = List.of();
        }

        // 复合键 "namespace/podName" 避免不同命名空间同名 Pod 互相覆盖
        Map<String, Map<String, Object>> metricsIndex = new HashMap<>();
        rawMetrics.forEach(m -> {
            String key = m.get("namespace") + "/" + m.get("podName");
            metricsIndex.put(key, m);
        });

        return rawPods.stream().map(raw -> {
            PodStatusResponse pod = new PodStatusResponse();
            pod.setName((String) raw.get("name"));
            pod.setNamespace((String) raw.get("namespace"));
            pod.setPhase((String) raw.get("phase"));
            pod.setNodeName((String) raw.get("nodeName"));
            Object restartCount = raw.get("restartCount");
            pod.setRestartCount(restartCount instanceof Number
                    ? ((Number) restartCount).intValue() : 0);
            @SuppressWarnings("unchecked")
            Map<String, String> labels = (Map<String, String>) raw.get("labels");
            pod.setLabels(labels);

            String metricsKey = pod.getNamespace() + "/" + pod.getName();
            Map<String, Object> metrics = metricsIndex.get(metricsKey);
            if (metrics != null) {
                pod.setCpuUsage((String) metrics.get("cpuUsage"));
                pod.setMemoryUsage((String) metrics.get("memoryUsage"));
            }
            Object cpuLimit = raw.get("cpuLimit");
            if (cpuLimit instanceof String s) {
                pod.setCpuLimit(s);
            }
            Object memoryLimit = raw.get("memoryLimit");
            if (memoryLimit instanceof String s) {
                pod.setMemoryLimit(s);
            }
            Object gpuCount = raw.get("gpuCount");
            if (gpuCount instanceof Number n) {
                pod.setGpuCount(n.intValue());
            }
            return pod;
        }).collect(Collectors.toList());
    }

    @Override
    public List<GpuNodeResponse> listGpuMetrics() {
        List<Map<String, Object>> gpuNodes;
        try {
            gpuNodes = k8sMetricsClient.listGpuNodes();
        } catch (Exception e) {
            log.warn("[Monitor] K8s GPU 节点查询失败，返回空列表: {}", e.getMessage());
            return List.of();
        }
        Map<String, Double> gpuTemperatures = gpuMetricsClient.listNodeGpuMaxTemperatures(k8sClientHolder.getEffectiveNamespace());

        List<GpuNodeResponse> result = new ArrayList<>();
        for (Map<String, Object> node : gpuNodes) {
            GpuNodeResponse resp = new GpuNodeResponse();
            resp.setName((String) node.get("name"));
            Object gpuTotal = node.get("gpuTotal");
            resp.setGpuTotal(gpuTotal instanceof Number ? ((Number) gpuTotal).intValue() : null);
            Object gpuAllocatable = node.get("gpuAllocatable");
            resp.setGpuAllocatable(gpuAllocatable instanceof Number ? ((Number) gpuAllocatable).intValue() : null);
            String nodeName = resp.getName();
            Double temp = gpuTemperatures.get(nodeName);
            resp.setGpuMaxTempCelsius(temp != null ? temp : -1);
            result.add(resp);
        }
        return result;
    }
}
