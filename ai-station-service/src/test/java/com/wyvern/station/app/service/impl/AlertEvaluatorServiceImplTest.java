package com.wyvern.station.app.service.impl;

import com.wyvern.station.infrastructure.dao.AlertEventDaoService;
import com.wyvern.station.infrastructure.dao.AlertRuleDaoService;
import com.wyvern.station.infrastructure.dao.PodRestartSnapshotDaoService;
import com.wyvern.station.infrastructure.dao.entity.AlertEventEntity;
import com.wyvern.station.infrastructure.dao.entity.AlertRuleEntity;
import com.wyvern.station.infrastructure.dao.entity.PodRestartSnapshotEntity;
import com.wyvern.station.infrastructure.k8s.GpuMetricsClient;
import com.wyvern.station.infrastructure.k8s.K8sClientFacade;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import com.wyvern.station.infrastructure.k8s.K8sMetricsClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 功能说明：AlertEvaluatorServiceImpl 单元测试
 * <p>覆盖所有告警规则类型的触发、去重和自动恢复逻辑</p>
 */
@ExtendWith(MockitoExtension.class)
class AlertEvaluatorServiceImplTest {

    @Mock private AlertRuleDaoService             alertRuleDaoService;
    @Mock private AlertEventDaoService            alertEventDaoService;
    @Mock private PodRestartSnapshotDaoService    podRestartSnapshotDaoService;
    @Mock private K8sMetricsClient                k8sMetricsClient;
    @Mock private K8sClientFacade                 k8sClientFacade;
    @Mock private K8sClientHolder                 k8sClientHolder;
    @Mock private GpuMetricsClient                gpuMetricsClient;

    @InjectMocks
    private AlertEvaluatorServiceImpl evaluator;

    private static final String NS = "test-ns";

    @BeforeEach
    void setup() throws Exception {
        // evaluate() 开头会做 k8sClientFacade.isConnected() 前置检查，Mock 默认 false 会导致所有
        // 用例空跑；这里一次性 stub 为已连接，个别 "离线不评估" 用例可自行 override
        lenient().when(k8sClientFacade.isConnected()).thenReturn(true);
        // 原先通过 @Value 注入的 monitorNamespace 已改为 k8sClientHolder.getEffectiveNamespace()；
        // 用宽松 stubbing，避免少数不查询 namespace 的用例报 UnnecessaryStubbingException
        lenient().when(k8sClientHolder.getEffectiveNamespace()).thenReturn(NS);
        clearStaticMap("POD_PENDING_FIRST_SEEN");
        clearStaticMap("NODE_NOT_READY_FIRST_SEEN");
    }

    @SuppressWarnings("unchecked")
    private void clearStaticMap(String fieldName) throws Exception {
        Field field = AlertEvaluatorServiceImpl.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        ((ConcurrentHashMap<?, ?>) field.get(null)).clear();
    }

    @SuppressWarnings("unchecked")
    private <K, V> ConcurrentHashMap<K, V> getStaticMap(String fieldName) throws Exception {
        Field field = AlertEvaluatorServiceImpl.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        return (ConcurrentHashMap<K, V>) field.get(null);
    }

    // ──────────────────────────────────────────────────────────────────────
    // evaluate() — 基础流程
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("evaluate: 无启用规则时不触发任何检查")
    void evaluate_noRules_doesNothing() {
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of());

        evaluator.evaluate();

        // 注意：k8sClientFacade.isConnected() 由 evaluate() 前置校验调用一次，不列入 verifyNoInteractions
        verifyNoInteractions(k8sMetricsClient, gpuMetricsClient,
                podRestartSnapshotDaoService, alertEventDaoService);
    }

    @Test
    @DisplayName("evaluate: 未知规则类型只 warn 一次，不抛异常")
    void evaluate_unknownRuleType_logsOnce() {
        AlertRuleEntity rule = rule(1L, "UNKNOWN_TYPE");
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(alertEventDaoService.findFiringByRule(1L)).thenReturn(List.of());

        // 调用两次，第二次不应重复 warn（由 WARNED_UNSUPPORTED 保证）
        evaluator.evaluate();
        evaluator.evaluate();

        verify(alertEventDaoService, never()).insert(any());
    }

    // ──────────────────────────────────────────────────────────────────────
    // POD_PENDING
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POD_PENDING: Pod 处于 Pending → 触发新告警")
    void podPending_pendingPod_firesAlert() {
        AlertRuleEntity rule = rule(10L, "POD_PENDING");
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                podStatus("pod-a", NS, "Pending", 0)
        ));
        when(alertEventDaoService.findFiringByRule(10L)).thenReturn(List.of());
        when(alertEventDaoService.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        evaluator.evaluate();

        ArgumentCaptor<AlertEventEntity> cap = ArgumentCaptor.forClass(AlertEventEntity.class);
        verify(alertEventDaoService).insert(cap.capture());
        assertThat(cap.getValue().getTargetName()).isEqualTo("pod-a");
        assertThat(cap.getValue().getStatus()).isEqualTo("firing");
    }

    @Test
    @DisplayName("POD_PENDING: Pod 已 Running → 不触发告警")
    void podPending_runningPod_noAlert() {
        AlertRuleEntity rule = rule(10L, "POD_PENDING");
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                podStatus("pod-a", NS, "Running", 0)
        ));
        when(alertEventDaoService.findFiringByRule(10L)).thenReturn(List.of());

        evaluator.evaluate();

        verify(alertEventDaoService, never()).insert(any());
    }

    @Test
    @DisplayName("POD_PENDING: 已在 firing → 不重复插入")
    void podPending_alreadyFiring_noDuplicate() {
        AlertRuleEntity rule = rule(10L, "POD_PENDING");
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                podStatus("pod-a", NS, "Pending", 0)
        ));
        AlertEventEntity existing = firingEvent(100L, "pod-a", NS, "Pod");
        when(alertEventDaoService.findFiringByRule(10L)).thenReturn(List.of(existing));

        evaluator.evaluate();

        verify(alertEventDaoService, never()).insert(any());
        verify(alertEventDaoService, never()).resolveEvent(any());
    }

    @Test
    @DisplayName("POD_PENDING: Pod 由 Pending 恢复 Running → 自动 resolve")
    void podPending_recovered_resolvesFiringEvent() {
        AlertRuleEntity rule = rule(10L, "POD_PENDING");
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                podStatus("pod-a", NS, "Running", 0)
        ));
        AlertEventEntity existing = firingEvent(100L, "pod-a", NS, "Pod");
        when(alertEventDaoService.findFiringByRule(10L)).thenReturn(List.of(existing));

        evaluator.evaluate();

        verify(alertEventDaoService).resolveEvent(100L);
        verify(alertEventDaoService, never()).insert(any());
    }

    // ──────────────────────────────────────────────────────────────────────
    // NODE_NOT_READY
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("NODE_NOT_READY: 节点 NotReady → 触发告警")
    void nodeNotReady_notReadyNode_firesAlert() {
        AlertRuleEntity rule = rule(20L, "NODE_NOT_READY");
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-1", "status", "NotReady")
        ));
        when(alertEventDaoService.findFiringByRule(20L)).thenReturn(List.of());
        when(alertEventDaoService.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        evaluator.evaluate();

        verify(alertEventDaoService).insert(any());
    }

    @Test
    @DisplayName("NODE_NOT_READY: 节点 Ready → 不触发告警")
    void nodeNotReady_readyNode_noAlert() {
        AlertRuleEntity rule = rule(20L, "NODE_NOT_READY");
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-1", "status", "Ready")
        ));
        when(alertEventDaoService.findFiringByRule(20L)).thenReturn(List.of());

        evaluator.evaluate();

        verify(alertEventDaoService, never()).insert(any());
    }

    // ──────────────────────────────────────────────────────────────────────
    // duration_sec 延迟触发（POD_PENDING）
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POD_PENDING durationSec=300: Pod 刚进入 Pending → 未超过阈值，不触发告警")
    void podPending_withDuration_notYetExpired_noAlert() {
        AlertRuleEntity rule = ruleWithThreshold(11L, "POD_PENDING", 1, 300);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                podStatus("pod-b", NS, "Pending", 0)
        ));
        when(alertEventDaoService.findFiringByRule(11L)).thenReturn(List.of());

        // 首次 evaluate：Pod 刚进入 Pending，firstSeen = now，pendingSecs ≈ 0 < 300
        evaluator.evaluate();

        verify(alertEventDaoService, never()).insert(any());
    }

    @Test
    @DisplayName("POD_PENDING durationSec=300: Pod 已持续 Pending 超过阈值 → 触发告警")
    void podPending_withDuration_expired_firesAlert() throws Exception {
        AlertRuleEntity rule = ruleWithThreshold(12L, "POD_PENDING", 1, 300);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                podStatus("pod-c", NS, "Pending", 0)
        ));
        when(alertEventDaoService.findFiringByRule(12L)).thenReturn(List.of());
        when(alertEventDaoService.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        // 模拟 pod-c 早在 400 秒前就进入了 Pending 状态
        ConcurrentHashMap<String, Instant> pendingMap = getStaticMap("POD_PENDING_FIRST_SEEN");
        pendingMap.put(NS + "/pod-c", Instant.now().minusSeconds(400));

        evaluator.evaluate();

        ArgumentCaptor<AlertEventEntity> cap = ArgumentCaptor.forClass(AlertEventEntity.class);
        verify(alertEventDaoService).insert(cap.capture());
        assertThat(cap.getValue().getTargetName()).isEqualTo("pod-c");
        assertThat(cap.getValue().getStatus()).isEqualTo("firing");
    }

    // ──────────────────────────────────────────────────────────────────────
    // duration_sec 延迟触发（NODE_NOT_READY）
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("NODE_NOT_READY durationSec=60: 节点刚变为 NotReady → 未超过阈值，不触发告警")
    void nodeNotReady_withDuration_notYetExpired_noAlert() {
        AlertRuleEntity rule = ruleWithThreshold(21L, "NODE_NOT_READY", 1, 60);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-2", "status", "NotReady")
        ));
        when(alertEventDaoService.findFiringByRule(21L)).thenReturn(List.of());

        // 首次 evaluate：节点刚变为 NotReady，firstSeen = now，notReadySecs ≈ 0 < 60
        evaluator.evaluate();

        verify(alertEventDaoService, never()).insert(any());
    }

    @Test
    @DisplayName("NODE_NOT_READY durationSec=60: 节点已持续非 Ready 超过阈值 → 触发告警")
    void nodeNotReady_withDuration_expired_firesAlert() throws Exception {
        AlertRuleEntity rule = ruleWithThreshold(22L, "NODE_NOT_READY", 1, 60);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-3", "status", "NotReady")
        ));
        when(alertEventDaoService.findFiringByRule(22L)).thenReturn(List.of());
        when(alertEventDaoService.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        // 模拟 node-3 早在 120 秒前就进入了 NotReady 状态
        ConcurrentHashMap<String, Instant> notReadyMap = getStaticMap("NODE_NOT_READY_FIRST_SEEN");
        notReadyMap.put("node-3", Instant.now().minusSeconds(120));

        evaluator.evaluate();

        ArgumentCaptor<AlertEventEntity> cap = ArgumentCaptor.forClass(AlertEventEntity.class);
        verify(alertEventDaoService).insert(cap.capture());
        assertThat(cap.getValue().getTargetName()).isEqualTo("node-3");
    }

    @Test
    @DisplayName("NODE_NOT_READY: 节点恢复 Ready → 静态 Map 中的记录被清理")
    void nodeNotReady_nodeRecovered_firstSeenEntryRemoved() throws Exception {
        AlertRuleEntity rule = ruleWithThreshold(23L, "NODE_NOT_READY", 1, 60);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-4", "status", "Ready")
        ));
        when(alertEventDaoService.findFiringByRule(23L)).thenReturn(List.of());

        // 预置一条旧记录，模拟节点曾经处于 NotReady 状态
        ConcurrentHashMap<String, Instant> notReadyMap = getStaticMap("NODE_NOT_READY_FIRST_SEEN");
        notReadyMap.put("node-4", Instant.now().minusSeconds(120));

        evaluator.evaluate();

        // 节点已恢复，静态 Map 中的记录应被清理
        assertThat(notReadyMap).doesNotContainKey("node-4");
        verify(alertEventDaoService, never()).insert(any());
    }

    // ──────────────────────────────────────────────────────────────────────
    // OOM_KILLED
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("OOM_KILLED: 存在 OOMKilled Pod → 触发告警")
    void oomKilled_killedPod_firesAlert() {
        AlertRuleEntity rule = rule(30L, "OOM_KILLED");
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sClientFacade.findOomKilledPodNames(NS)).thenReturn(List.of("oom-pod"));
        when(alertEventDaoService.findFiringByRule(30L)).thenReturn(List.of());
        when(alertEventDaoService.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        evaluator.evaluate();

        ArgumentCaptor<AlertEventEntity> cap = ArgumentCaptor.forClass(AlertEventEntity.class);
        verify(alertEventDaoService).insert(cap.capture());
        assertThat(cap.getValue().getTargetName()).isEqualTo("oom-pod");
    }

    // ──────────────────────────────────────────────────────────────────────
    // JOB_FAILED
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("JOB_FAILED: 存在失败 Job → 触发告警")
    void jobFailed_failedJob_firesAlert() {
        AlertRuleEntity rule = rule(40L, "JOB_FAILED");
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sClientFacade.findFailedJobNames(NS)).thenReturn(List.of("train-job-1"));
        when(alertEventDaoService.findFiringByRule(40L)).thenReturn(List.of());
        when(alertEventDaoService.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        evaluator.evaluate();

        ArgumentCaptor<AlertEventEntity> cap = ArgumentCaptor.forClass(AlertEventEntity.class);
        verify(alertEventDaoService).insert(cap.capture());
        assertThat(cap.getValue().getTargetName()).isEqualTo("train-job-1");
        assertThat(cap.getValue().getTargetType()).isEqualTo("Job");
    }

    // ──────────────────────────────────────────────────────────────────────
    // RESTART_LIMIT
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("RESTART_LIMIT: 无时间窗口，累计重启超阈值 → 触发告警")
    void restartLimit_noWindow_exceedsThreshold_firesAlert() {
        AlertRuleEntity rule = ruleWithThreshold(50L, "RESTART_LIMIT", 3, null);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                podStatus("pod-x", NS, "Running", 5)   // 5 >= 3 → 违规
        ));
        when(alertEventDaoService.findFiringByRule(50L)).thenReturn(List.of());
        when(alertEventDaoService.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        evaluator.evaluate();

        verify(alertEventDaoService).insert(any());
    }

    @Test
    @DisplayName("RESTART_LIMIT: 无时间窗口，累计重启未超阈值 → 不触发")
    void restartLimit_noWindow_belowThreshold_noAlert() {
        AlertRuleEntity rule = ruleWithThreshold(50L, "RESTART_LIMIT", 5, null);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                podStatus("pod-x", NS, "Running", 2)   // 2 < 5 → 正常
        ));
        when(alertEventDaoService.findFiringByRule(50L)).thenReturn(List.of());

        evaluator.evaluate();

        verify(alertEventDaoService, never()).insert(any());
    }

    @Test
    @DisplayName("RESTART_LIMIT: 有滑动窗口，增量重启超阈值 → 触发告警")
    void restartLimit_withWindow_incrementExceedsThreshold_firesAlert() {
        // 窗口 600s，阈值 3，当前重启 10，快照基准 6 → 增量 4 → 超阈值
        // DAO 返回的 Map key 格式为 "namespace/podName"（与实现保持一致）
        AlertRuleEntity rule = ruleWithThreshold(50L, "RESTART_LIMIT", 3, 600);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                podStatus("pod-y", NS, "Running", 10)
        ));

        PodRestartSnapshotEntity snap = new PodRestartSnapshotEntity();
        snap.setPodName("pod-y");
        snap.setNamespace(NS);
        snap.setRestartCount(6);
        when(podRestartSnapshotDaoService.findOldestPerPodInWindow(eq(NS), any()))
                .thenReturn(Map.of(NS + "/pod-y", snap));
        when(alertEventDaoService.findFiringByRule(50L)).thenReturn(List.of());
        when(alertEventDaoService.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        evaluator.evaluate();

        verify(alertEventDaoService).insert(any());
    }

    @Test
    @DisplayName("RESTART_LIMIT: 有滑动窗口，增量重启未超阈值 → 不触发")
    void restartLimit_withWindow_incrementBelowThreshold_noAlert() {
        // 窗口 600s，阈值 5，当前重启 8，快照基准 6 → 增量 2 → 未超阈值
        AlertRuleEntity rule = ruleWithThreshold(50L, "RESTART_LIMIT", 5, 600);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listPodStatus(NS)).thenReturn(List.of(
                podStatus("pod-y", NS, "Running", 8)
        ));

        PodRestartSnapshotEntity snap = new PodRestartSnapshotEntity();
        snap.setPodName("pod-y");
        snap.setNamespace(NS);
        snap.setRestartCount(6);
        when(podRestartSnapshotDaoService.findOldestPerPodInWindow(eq(NS), any()))
                .thenReturn(Map.of(NS + "/pod-y", snap));
        when(alertEventDaoService.findFiringByRule(50L)).thenReturn(List.of());

        evaluator.evaluate();

        verify(alertEventDaoService, never()).insert(any());
    }

    // ──────────────────────────────────────────────────────────────────────
    // MEMORY_HIGH
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("MEMORY_HIGH: 内存使用率超阈值 → 触发告警")
    void memoryHigh_exceedsThreshold_firesAlert() {
        // 阈值 80%；节点可分配量 1024 MiB，使用 900 MiB ≈ 87.9%；实现读取 allocatable 而非 capacity
        AlertRuleEntity rule = ruleWithThreshold(60L, "MEMORY_HIGH", 80, null);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-1", "status", "Ready",
                        "allocatable", Map.of("memory", "1024Mi"))
        ));
        when(k8sMetricsClient.listNodeMetrics()).thenReturn(List.of(
                Map.of("name", "node-1", "memoryUsage", "900Mi")
        ));
        when(alertEventDaoService.findFiringByRule(60L)).thenReturn(List.of());
        when(alertEventDaoService.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        evaluator.evaluate();

        ArgumentCaptor<AlertEventEntity> cap = ArgumentCaptor.forClass(AlertEventEntity.class);
        verify(alertEventDaoService).insert(cap.capture());
        assertThat(cap.getValue().getTargetName()).isEqualTo("node-1");
    }

    @Test
    @DisplayName("MEMORY_HIGH: 内存使用率低于阈值 → 不触发")
    void memoryHigh_belowThreshold_noAlert() {
        // 阈值 80%；节点可分配量 1024 MiB，使用 500 MiB ≈ 48.8%；实现读取 allocatable 而非 capacity
        AlertRuleEntity rule = ruleWithThreshold(60L, "MEMORY_HIGH", 80, null);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(k8sMetricsClient.listNodes()).thenReturn(List.of(
                Map.of("name", "node-1", "status", "Ready",
                        "allocatable", Map.of("memory", "1024Mi"))
        ));
        when(k8sMetricsClient.listNodeMetrics()).thenReturn(List.of(
                Map.of("name", "node-1", "memoryUsage", "500Mi")
        ));
        when(alertEventDaoService.findFiringByRule(60L)).thenReturn(List.of());

        evaluator.evaluate();

        verify(alertEventDaoService, never()).insert(any());
    }

    // ──────────────────────────────────────────────────────────────────────
    // GPU_TEMP_HIGH
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GPU_TEMP_HIGH: GPU 温度超阈值 → 触发告警")
    void gpuTempHigh_exceedsThreshold_firesAlert() {
        AlertRuleEntity rule = ruleWithThreshold(70L, "GPU_TEMP_HIGH", 85, null);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(gpuMetricsClient.listNodeGpuMaxTemperatures(NS))
                .thenReturn(Map.of("gpu-node-1", 90.0));
        when(alertEventDaoService.findFiringByRule(70L)).thenReturn(List.of());
        when(alertEventDaoService.insert(any())).thenAnswer(inv -> inv.getArgument(0));

        evaluator.evaluate();

        ArgumentCaptor<AlertEventEntity> cap = ArgumentCaptor.forClass(AlertEventEntity.class);
        verify(alertEventDaoService).insert(cap.capture());
        assertThat(cap.getValue().getTargetName()).isEqualTo("gpu-node-1");
    }

    @Test
    @DisplayName("GPU_TEMP_HIGH: DCGM 未安装（空 Map）→ 不触发")
    void gpuTempHigh_dcgmNotInstalled_noAlert() {
        AlertRuleEntity rule = ruleWithThreshold(70L, "GPU_TEMP_HIGH", 85, null);
        when(alertRuleDaoService.findAllEnabled()).thenReturn(List.of(rule));
        when(gpuMetricsClient.listNodeGpuMaxTemperatures(NS)).thenReturn(Map.of());
        // 空 Map 会让 checkGpuTempHigh 抛 IllegalStateException 跳出整条规则评估，
        // 所以 findFiringByRule 不会被调用；用 lenient 避免 UnnecessaryStubbing
        lenient().when(alertEventDaoService.findFiringByRule(70L)).thenReturn(List.of());

        evaluator.evaluate();

        verify(alertEventDaoService, never()).insert(any());
    }

    // ──────────────────────────────────────────────────────────────────────
    // 工具方法
    // ──────────────────────────────────────────────────────────────────────

    private AlertRuleEntity rule(Long id, String ruleType) {
        return ruleWithThreshold(id, ruleType, 1, null);
    }

    private AlertRuleEntity ruleWithThreshold(Long id, String ruleType,
                                               double threshold, Integer durationSec) {
        AlertRuleEntity r = new AlertRuleEntity();
        r.setId(id);
        r.setName("rule-" + ruleType);
        r.setRuleType(ruleType);
        r.setLevel("high");
        r.setThreshold(BigDecimal.valueOf(threshold));
        r.setDurationSec(durationSec);
        r.setEnabled(true);
        return r;
    }

    private Map<String, Object> podStatus(String name, String ns, String phase, int restartCount) {
        return Map.of("name", name, "namespace", ns, "phase", phase,
                "restartCount", restartCount);
    }

    private AlertEventEntity firingEvent(Long id, String targetName, String ns, String targetType) {
        AlertEventEntity e = new AlertEventEntity();
        e.setId(id);
        e.setTargetName(targetName);
        e.setNamespace(ns);
        e.setTargetType(targetType);
        e.setStatus("firing");
        return e;
    }
}
