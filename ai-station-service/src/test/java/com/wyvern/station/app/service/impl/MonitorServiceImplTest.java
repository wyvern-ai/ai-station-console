package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.response.ActiveClusterStatusResponse;
import com.wyvern.station.adapter.vo.response.GpuNodeResponse;
import com.wyvern.station.adapter.vo.response.MonitorOverviewResponse;
import com.wyvern.station.adapter.vo.response.NodeInfoResponse;
import com.wyvern.station.adapter.vo.response.PodStatusResponse;
import com.wyvern.station.app.service.K8sClusterService;
import com.wyvern.station.common.enumeration.K8sConnectionStateEnum;
import com.wyvern.station.infrastructure.dao.AlertEventDaoService;
import com.wyvern.station.infrastructure.dao.DeploymentRecordDaoService;
import com.wyvern.station.infrastructure.k8s.GpuMetricsClient;
import com.wyvern.station.infrastructure.k8s.K8sClientFacade;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import com.wyvern.station.infrastructure.k8s.K8sMetricsClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * 功能说明：MonitorServiceImpl 单元测试
 * <p>覆盖监控总览、节点列表、Pod 指标查询的核心路径，包含指标数据缺失的降级场景</p>
 */
@ExtendWith(MockitoExtension.class)
class MonitorServiceImplTest {

    @Mock private DeploymentRecordDaoService deploymentRecordDaoService;
    @Mock private AlertEventDaoService       alertEventDaoService;
    @Mock private K8sMetricsClient           k8sMetricsClient;
    @Mock private GpuMetricsClient           gpuMetricsClient;
    @Mock private K8sClientFacade            k8sClientFacade;
    @Mock private K8sClusterService          k8sClusterService;
    @Mock private K8sClientHolder            k8sClientHolder;

    @InjectMocks
    private MonitorServiceImpl service;

    private static final String NS = "platform";

    @BeforeEach
    void setUp() {
        ActiveClusterStatusResponse connectedStatus = new ActiveClusterStatusResponse();
        connectedStatus.setConnected(true);
        connectedStatus.setConnectionState(K8sConnectionStateEnum.CONNECTED);
        connectedStatus.setAnyClusterRegistered(true);
        connectedStatus.setActiveClusterId(1L);
        connectedStatus.setActiveClusterName("默认集群");
        lenient().when(k8sClusterService.getActiveStatus()).thenReturn(connectedStatus);
        lenient().when(k8sClientHolder.getEffectiveNamespace()).thenReturn(NS);
    }

    // ──────────────────────────────────────────────────────────────────────
    // getOverview
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getOverview: 正确聚合部署数量、节点数量和活跃告警数")
    void getOverview_aggregatesAllStats() {
        when(deploymentRecordDaoService.countAll()).thenReturn(3L);
        Map<String, Long> counts = new HashMap<>();
        counts.put("Running", 1L);
        counts.put("Failed", 1L);
        counts.put("Pending", 1L);
        when(deploymentRecordDaoService.countGroupByStatus(any())).thenReturn(counts);

        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-1", "status", "Ready"),
                Map.of("name", "node-2", "status", "NotReady")
        ));
        when(k8sMetricsClient.listNodeMetrics()).thenReturn(List.of());
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of());
        when(k8sMetricsClient.listPodMetrics(NS)).thenReturn(List.of());

        when(alertEventDaoService.countFiring()).thenReturn(2L);

        MonitorOverviewResponse result = service.getOverview();

        assertThat(result.getTotalDeployments()).isEqualTo(3);
        assertThat(result.getRunningCount()).isEqualTo(1);
        assertThat(result.getFailedCount()).isEqualTo(1);
        assertThat(result.getDeployingCount()).isEqualTo(1);
        assertThat(result.getTotalNodes()).isEqualTo(2);
        assertThat(result.getReadyNodes()).isEqualTo(1);
        assertThat(result.getActiveAlerts()).isEqualTo(2);
        assertThat(result.isK8sConnected()).isTrue();
        assertThat(result.getK8sConnectionStateEnum()).isEqualTo(K8sConnectionStateEnum.CONNECTED);
        assertThat(result.isK8sStoredConfigPresent()).isTrue();
        assertThat(result.getActiveClusterName()).isEqualTo("默认集群");
    }

    @Test
    @DisplayName("getOverview: 无活跃集群时 k8sConnected 为 false")
    void getOverview_k8sDisconnected() {
        ActiveClusterStatusResponse notConfigured = new ActiveClusterStatusResponse();
        notConfigured.setConnected(false);
        notConfigured.setConnectionState(K8sConnectionStateEnum.NOT_CONFIGURED);
        notConfigured.setMessage("尚未注册任何集群");
        notConfigured.setAnyClusterRegistered(false);
        when(k8sClusterService.getActiveStatus()).thenReturn(notConfigured);
        when(deploymentRecordDaoService.countAll()).thenReturn(0L);
        when(deploymentRecordDaoService.countGroupByStatus(any())).thenReturn(Map.of());
        when(k8sMetricsClient.listNodes()).thenReturn(List.of());
        when(k8sMetricsClient.listNodeMetrics()).thenReturn(List.of());
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of());
        when(k8sMetricsClient.listPodMetrics(NS)).thenReturn(List.of());
        when(alertEventDaoService.countFiring()).thenReturn(0L);

        MonitorOverviewResponse result = service.getOverview();

        assertThat(result.isK8sConnected()).isFalse();
        assertThat(result.getK8sConnectionStateEnum()).isEqualTo(K8sConnectionStateEnum.NOT_CONFIGURED);
        assertThat(result.isK8sStoredConfigPresent()).isFalse();
    }

    @Test
    @DisplayName("getOverview: 无部署无告警 → 所有计数为 0")
    void getOverview_empty_allCountsZero() {
        when(deploymentRecordDaoService.countAll()).thenReturn(0L);
        when(deploymentRecordDaoService.countGroupByStatus(any())).thenReturn(Map.of());
        when(k8sMetricsClient.listNodes()).thenReturn(List.of());
        when(k8sMetricsClient.listNodeMetrics()).thenReturn(List.of());
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of());
        when(k8sMetricsClient.listPodMetrics(NS)).thenReturn(List.of());
        when(alertEventDaoService.countFiring()).thenReturn(0L);

        MonitorOverviewResponse result = service.getOverview();

        assertThat(result.getTotalDeployments()).isZero();
        assertThat(result.getActiveAlerts()).isZero();
        assertThat(result.getTotalNodes()).isZero();
    }

    @Test
    @DisplayName("getOverview: Pending 状态计入 deployingCount")
    void getOverview_pendingCountedAsDeploying() {
        when(deploymentRecordDaoService.countAll()).thenReturn(2L);
        Map<String, Long> counts = new HashMap<>();
        // DeploymentStatusEnum.PENDING.getValue() == "Pending"，服务端仅以此 key 汇总为 deployingCount
        counts.put("Pending", 2L);
        when(deploymentRecordDaoService.countGroupByStatus(any())).thenReturn(counts);
        when(k8sMetricsClient.listNodes()).thenReturn(List.of());
        when(k8sMetricsClient.listNodeMetrics()).thenReturn(List.of());
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of());
        when(k8sMetricsClient.listPodMetrics(NS)).thenReturn(List.of());
        when(alertEventDaoService.countFiring()).thenReturn(0L);

        MonitorOverviewResponse result = service.getOverview();

        assertThat(result.getDeployingCount()).isEqualTo(2);
    }

    // ──────────────────────────────────────────────────────────────────────
    // listNodes
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("listNodes: 节点信息与 Metrics 正确合并")
    void listNodes_mergesMetrics() {
        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-1", "status", "Ready")
        ));
        when(k8sMetricsClient.listNodeMetrics()).thenReturn(List.of(
                Map.of("name", "node-1", "cpuUsage", "500m", "memoryUsage", "2Gi")
        ));

        List<NodeInfoResponse> result = service.listNodes();

        assertThat(result).hasSize(1);
        NodeInfoResponse node = result.get(0);
        assertThat(node.getName()).isEqualTo("node-1");
        assertThat(node.getStatus()).isEqualTo("Ready");
        assertThat(node.getCpuUsage()).isEqualTo("500m");
        assertThat(node.getMemoryUsage()).isEqualTo("2Gi");
    }

    @Test
    @DisplayName("listNodes: Metrics Server 未安装时 CPU/内存使用量为 null")
    void listNodes_noMetrics_usageNull() {
        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-1", "status", "Ready")
        ));
        when(k8sMetricsClient.listNodeMetrics()).thenReturn(List.of());

        List<NodeInfoResponse> result = service.listNodes();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCpuUsage()).isNull();
        assertThat(result.get(0).getMemoryUsage()).isNull();
    }

    @Test
    @DisplayName("listNodes: 返回多个节点，含 NotReady 节点")
    void listNodes_multipleNodes_includesNotReady() {
        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-1", "status", "Ready"),
                Map.of("name", "node-2", "status", "NotReady")
        ));
        when(k8sMetricsClient.listNodeMetrics()).thenReturn(List.of());

        List<NodeInfoResponse> result = service.listNodes();

        assertThat(result).hasSize(2);
        assertThat(result.stream().filter(n -> "NotReady".equals(n.getStatus())).count()).isEqualTo(1);
    }

    // ──────────────────────────────────────────────────────────────────────
    // listPodMetrics
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("listPodMetrics: Pod 状态与 Metrics 正确合并")
    void listPodMetrics_mergesMetrics() {
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                Map.of("name", "my-pod-1", "namespace", NS, "phase", "Running", "restartCount", 0)
        ));
        when(k8sMetricsClient.listPodMetrics(NS)).thenReturn(List.of(
                Map.of("podName", "my-pod-1", "namespace", NS, "cpuUsage", "100m", "memoryUsage", "512Mi")
        ));

        List<PodStatusResponse> result = service.listPodMetrics(NS);

        assertThat(result).hasSize(1);
        PodStatusResponse pod = result.get(0);
        assertThat(pod.getName()).isEqualTo("my-pod-1");
        assertThat(pod.getPhase()).isEqualTo("Running");
        assertThat(pod.getCpuUsage()).isEqualTo("100m");
        assertThat(pod.getMemoryUsage()).isEqualTo("512Mi");
    }

    @Test
    @DisplayName("listPodMetrics: 无 Metrics 时 CPU/内存使用量为 null")
    void listPodMetrics_noMetrics_usageNull() {
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                Map.of("name", "my-pod-1", "namespace", NS, "phase", "Running", "restartCount", 2)
        ));
        when(k8sMetricsClient.listPodMetrics(NS)).thenReturn(List.of());

        List<PodStatusResponse> result = service.listPodMetrics(NS);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getRestartCount()).isEqualTo(2);
        assertThat(result.get(0).getCpuUsage()).isNull();
    }

    @Test
    @DisplayName("listPodMetrics: Pod 列表为空 → 返回空列表")
    void listPodMetrics_empty_returnsEmptyList() {
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of());
        when(k8sMetricsClient.listPodMetrics(NS)).thenReturn(List.of());

        List<PodStatusResponse> result = service.listPodMetrics(NS);

        assertThat(result).isEmpty();
    }

    // ──────────────────────────────────────────────────────────────────────
    // listGpuMetrics
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("listGpuMetrics: GPU 节点信息与温度正确合并")
    void listGpuMetrics_mergesTemperature() {
        Map<String, Object> gpuNode = new HashMap<>();
        gpuNode.put("name", "gpu-node-1");
        gpuNode.put("gpuTotal", 4);
        gpuNode.put("gpuAllocatable", 4);
        when(k8sMetricsClient.listGpuNodes()).thenReturn(List.of(gpuNode));
        when(gpuMetricsClient.listNodeGpuMaxTemperatures(NS))
                .thenReturn(Map.of("gpu-node-1", 72.5));

        List<GpuNodeResponse> result = service.listGpuMetrics();

        assertThat(result).hasSize(1);
        GpuNodeResponse resp = result.get(0);
        assertThat(resp.getName()).isEqualTo("gpu-node-1");
        assertThat(resp.getGpuTotal()).isEqualTo(4);
        assertThat(resp.getGpuAllocatable()).isEqualTo(4);
        assertThat(resp.getGpuMaxTempCelsius()).isEqualTo(72.5);
    }

    @Test
    @DisplayName("listGpuMetrics: 无温度数据时 gpuMaxTempCelsius 为 -1")
    void listGpuMetrics_noTemperature_defaultsToMinusOne() {
        Map<String, Object> gpuNode = new HashMap<>();
        gpuNode.put("name", "gpu-node-1");
        gpuNode.put("gpuTotal", 2);
        gpuNode.put("gpuAllocatable", 2);
        when(k8sMetricsClient.listGpuNodes()).thenReturn(List.of(gpuNode));
        when(gpuMetricsClient.listNodeGpuMaxTemperatures(NS)).thenReturn(Map.of());

        List<GpuNodeResponse> result = service.listGpuMetrics();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getGpuMaxTempCelsius()).isEqualTo(-1.0);
    }

    @Test
    @DisplayName("listGpuMetrics: 无 GPU 节点 → 返回空列表")
    void listGpuMetrics_noGpuNodes_returnsEmptyList() {
        when(k8sMetricsClient.listGpuNodes()).thenReturn(List.of());
        when(gpuMetricsClient.listNodeGpuMaxTemperatures(NS)).thenReturn(Map.of());

        List<GpuNodeResponse> result = service.listGpuMetrics();

        assertThat(result).isEmpty();
    }

}
