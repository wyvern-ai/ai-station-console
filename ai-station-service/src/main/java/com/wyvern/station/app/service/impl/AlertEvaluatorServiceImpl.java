package com.wyvern.station.app.service.impl;

import com.wyvern.station.app.service.AlertEvaluatorService;
import com.wyvern.station.common.enumeration.AlertRuleTypeEnum;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 功能说明：告警规则评估服务实现
 * <p>支持以下规则类型：<br>
 * - RESTART_LIMIT   Pod 滑动窗口内重启增量超过阈值<br>
 * - POD_PENDING     Pod 长时间处于 Pending 状态<br>
 * - NODE_NOT_READY  节点 Ready 条件不满足<br>
 * - OOM_KILLED      Pod 容器发生 OOMKilled<br>
 * - JOB_FAILED      Job 存在失败记录且未成功<br>
 * - MEMORY_HIGH     节点内存使用率超过阈值（需 Metrics Server）<br>
 * - GPU_TEMP_HIGH   GPU 温度超过阈值（需 DCGM Exporter）
 * </p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertEvaluatorServiceImpl implements AlertEvaluatorService {

    private final AlertRuleDaoService             alertRuleDaoService;
    private final AlertEventDaoService            alertEventDaoService;
    private final PodRestartSnapshotDaoService    podRestartSnapshotDaoService;
    private final K8sMetricsClient                k8sMetricsClient;
    private final K8sClientFacade                 k8sClientFacade;
    private final K8sClientHolder                 k8sClientHolder;
    private final GpuMetricsClient                gpuMetricsClient;

    /**
     * 违规描述：用于在评估过程中传递单次违规的目标信息
     *
     * @param targetName 目标名称（Pod 名、节点名、Job 名）
     * @param targetType 目标类型：Pod / Node / Job
     * @param namespace  命名空间（节点为空字符串）
     * @param message    告警内容
     */
    private record AlertViolation(String targetName, String targetType, String namespace, String message) {}

    /** 已告警过「未支持规则类型」的 ruleType 集合，保证每种类型只 warn 一次 */
    private static final Set<String> WARNED_UNSUPPORTED = ConcurrentHashMap.newKeySet();

    /**
     * Pod 首次进入 Pending 状态的时间记录（key = namespace/podName）。
     * 用于实现 POD_PENDING 规则的 duration_sec 时间窗口逻辑：
     * 仅当 Pod 持续 Pending 超过 duration_sec 秒时才触发告警。
     */
    private static final ConcurrentHashMap<String, Instant> POD_PENDING_FIRST_SEEN = new ConcurrentHashMap<>();

    /**
     * 节点首次进入非 Ready 状态的时间记录（key = nodeName）。
     * 用于实现 NODE_NOT_READY 规则的 duration_sec 时间窗口逻辑：
     * 仅当节点持续非 Ready 超过 duration_sec 秒时才触发告警。
     */
    private static final ConcurrentHashMap<String, Instant> NODE_NOT_READY_FIRST_SEEN = new ConcurrentHashMap<>();

    @Override
    public void evaluate() {
        if (!k8sClientFacade.isConnected()) {
            log.debug("[AlertEval] K3s 未连接，跳过告警评估");
            return;
        }
        List<AlertRuleEntity> rules = alertRuleDaoService.findAllEnabled();
        if (rules.isEmpty()) {
            return;
        }
        log.debug("[AlertEval] 开始评估 {} 条启用规则", rules.size());
        for (AlertRuleEntity rule : rules) {
            try {
                evaluateRule(rule);
            } catch (IllegalStateException ise) {
                // 预期的"跳过"条件（如 DCGM 未就绪、数据源暂不可用），仅 debug 记录，不打堆栈
                log.debug("[AlertEval] 规则评估跳过: rule={}, reason={}", rule.getName(), ise.getMessage());
            } catch (Exception e) {
                log.warn("[AlertEval] 规则评估异常: rule={}", rule.getName(), e);
            }
        }
    }

    private void evaluateRule(AlertRuleEntity rule) {
        List<AlertViolation> violations = checkViolations(rule);

        List<AlertEventEntity> firingEvents = alertEventDaoService.findFiringByRule(rule.getId());
        Map<String, AlertEventEntity> firingIndex = new HashMap<>();
        firingEvents.forEach(e -> firingIndex.put(eventKey(e.getTargetName(), e.getNamespace(), e.getTargetType()), e));

        Set<String> violationKeys = new HashSet<>();
        for (AlertViolation v : violations) {
            String key = eventKey(v.targetName(), v.namespace(), v.targetType());
            violationKeys.add(key);
            if (!firingIndex.containsKey(key)) {
                fireAlert(rule, v);
            }
        }

        for (Map.Entry<String, AlertEventEntity> entry : firingIndex.entrySet()) {
            if (!violationKeys.contains(entry.getKey())) {
                alertEventDaoService.resolveEvent(entry.getValue().getId());
                log.info("[AlertEval] 告警自动恢复: rule={}, target={}",
                        rule.getName(), entry.getKey());
            }
        }
    }

    private List<AlertViolation> checkViolations(AlertRuleEntity rule) {
        AlertRuleTypeEnum ruleType = AlertRuleTypeEnum.fromCode(rule.getRuleType());
        if (ruleType == null) {
            if (WARNED_UNSUPPORTED.add(rule.getRuleType())) {
                log.warn("[AlertEval] 未支持的规则类型: {}（该规则将被跳过，请检查规则配置或升级服务版本）",
                        rule.getRuleType());
            }
            return List.of();
        }
        return switch (ruleType) {
            case RESTART_LIMIT  -> checkRestartLimit(rule);
            case POD_PENDING    -> checkPodPending(rule);
            case NODE_NOT_READY -> checkNodeNotReady(rule);
            case OOM_KILLED     -> checkOomKilled();
            case JOB_FAILED     -> checkJobFailed();
            case MEMORY_HIGH    -> checkMemoryHigh(rule);
            case GPU_TEMP_HIGH  -> checkGpuTempHigh(rule);
        };
    }

    // ──────────────────────────────────────────────────────────────────────
    // RESTART_LIMIT — 滑动时间窗口内的增量重启次数
    // ──────────────────────────────────────────────────────────────────────

    /**
     * 功能说明：检查 Pod 在 durationSec 时间窗口内的增量重启次数是否超过阈值
     * <p>采用单次批量查询替代逐 Pod 查询，避免 N+1 问题：
     * 一次性加载命名空间内窗口时间段内所有 Pod 最早快照，再遍历当前 Pod 列表做差值计算。
     * 若窗口内无快照，则以当前累计重启数作为保守估计（偏严，可能误报）。</p>
     *
     * @param rule 告警规则（threshold = 重启次数阈值，durationSec = 时间窗口秒数）
     * @return 违规 Pod 列表
     */
    private List<AlertViolation> checkRestartLimit(AlertRuleEntity rule) {
        int threshold   = rule.getThreshold() != null ? rule.getThreshold().intValue() : 5;
        int durationSec = rule.getDurationSec() != null && rule.getDurationSec() > 0
                ? rule.getDurationSec() : 0;
        Date windowStart = durationSec > 0
                ? Date.from(Instant.now().minusSeconds(durationSec)) : null;

        // 批量查询：单次 DB 查询取得命名空间内所有 Pod 的最早快照，避免 N+1 查询
        Map<String, PodRestartSnapshotEntity> snapshotMap =
                windowStart != null
                        ? podRestartSnapshotDaoService.findOldestPerPodInWindow(k8sClientHolder.getEffectiveNamespace(), windowStart)
                        : Map.of();

        List<Map<String, Object>> podList;
        try {
            podList = k8sMetricsClient.listPodStatus(k8sClientHolder.getEffectiveNamespace());
        } catch (Exception e) {
            // K8s API 不可用时抛出，防止已触发的 RESTART_LIMIT 告警被自动恢复（假恢复）。
            // 与 MEMORY_HIGH / NODE_NOT_READY / GPU_TEMP_HIGH 保持一致的异常处理语义。
            log.warn("[AlertEval] 获取 Pod 状态失败，跳过本次 RESTART_LIMIT 规则评估: {}", e.getMessage());
            throw new IllegalStateException("Pod 状态查询失败，跳过评估", e);
        }

        List<AlertViolation> result = new ArrayList<>();
        for (Map<String, Object> pod : podList) {
            int currentCount = pod.get("restartCount") instanceof Number n ? n.intValue() : 0;
            String podName   = (String) pod.get("name");
            String ns        = (String) pod.get("namespace");
            // 复合键 "namespace/podName" 避免跨命名空间同名 Pod 的快照互相覆盖
            String snapshotKey = ns + "/" + podName;

            int effectiveRestarts;
            if (windowStart != null) {
                PodRestartSnapshotEntity snapshot = snapshotMap.get(snapshotKey);
                int baseCount = snapshot != null ? snapshot.getRestartCount() : 0;
                effectiveRestarts = Math.max(0, currentCount - baseCount);
            } else {
                effectiveRestarts = currentCount;
            }

            if (effectiveRestarts >= threshold) {
                String message = durationSec > 0
                        ? String.format("Pod 在 %ds 内重启 %d 次，超过阈值 %d", durationSec, effectiveRestarts, threshold)
                        : String.format("Pod 累计重启 %d 次，超过阈值 %d", effectiveRestarts, threshold);
                result.add(new AlertViolation(podName, "Pod", ns, message));
            }
        }
        return result;
    }

    // ──────────────────────────────────────────────────────────────────────
    // POD_PENDING
    // ──────────────────────────────────────────────────────────────────────

    /**
     * 功能说明：检查 Pod 是否长时间处于 Pending 状态
     * <p>根据规则的 {@code durationSec} 字段决定持续时间阈值：
     * 仅当 Pod 持续 Pending 超过 {@code durationSec} 秒后才加入违规列表。
     * 若 {@code durationSec} 为 null 或 0，则任意 Pending 即触发告警。</p>
     *
     * @param rule 告警规则（durationSec = 持续 Pending 秒数阈值）
     * @return 违规 Pod 列表
     */
    private List<AlertViolation> checkPodPending(AlertRuleEntity rule) {
        int durationSec = rule.getDurationSec() != null && rule.getDurationSec() > 0
                ? rule.getDurationSec() : 0;
        Instant now = Instant.now();

        List<Map<String, Object>> allPods = k8sMetricsClient.listPodStatus(k8sClientHolder.getEffectiveNamespace());
        Set<String> currentPendingKeys = new HashSet<>();

        List<AlertViolation> result = new ArrayList<>();
        for (Map<String, Object> pod : allPods) {
            if (!"Pending".equals(pod.get("phase"))) {
                continue;
            }
            String podName = (String) pod.get("name");
            String ns      = (String) pod.get("namespace");
            String key     = ns + "/" + podName;
            currentPendingKeys.add(key);

            Instant firstSeen = POD_PENDING_FIRST_SEEN.computeIfAbsent(key, k -> now);
            long pendingSecs  = now.getEpochSecond() - firstSeen.getEpochSecond();

            if (durationSec <= 0 || pendingSecs >= durationSec) {
                String message = durationSec > 0
                        ? String.format("Pod 已持续 Pending %ds，超过阈值 %ds", pendingSecs, durationSec)
                        : "Pod 处于 Pending 状态";
                result.add(new AlertViolation(podName, "Pod", ns, message));
            }
        }

        // 清理已不再 Pending 的 Pod，避免内存泄漏及旧时间戳干扰
        POD_PENDING_FIRST_SEEN.keySet().retainAll(currentPendingKeys);

        return result;
    }

    // ──────────────────────────────────────────────────────────────────────
    // NODE_NOT_READY
    // ──────────────────────────────────────────────────────────────────────

    /**
     * 功能说明：检查节点是否长时间处于非 Ready 状态
     * <p>根据规则的 {@code durationSec} 字段决定持续时间阈值：
     * 仅当节点持续非 Ready 超过 {@code durationSec} 秒后才加入违规列表。
     * 若 {@code durationSec} 为 null 或 0，则任意非 Ready 即触发告警。</p>
     *
     * @param rule 告警规则（durationSec = 持续非 Ready 秒数阈值）
     * @return 违规节点列表
     */
    private List<AlertViolation> checkNodeNotReady(AlertRuleEntity rule) {
        int durationSec = rule.getDurationSec() != null && rule.getDurationSec() > 0
                ? rule.getDurationSec() : 0;
        Instant now = Instant.now();

        List<Map<String, Object>> allNodes;
        try {
            allNodes = k8sMetricsClient.listNodes();
        } catch (Exception e) {
            // K8s API 故障时抛出，防止已触发的 NODE_NOT_READY 告警被错误自动恢复（假恢复）。
            log.warn("[AlertEval] 获取节点列表失败，跳过本次 NODE_NOT_READY 规则评估: {}", e.getMessage());
            throw new IllegalStateException("节点列表查询失败，跳过评估", e);
        }
        Set<String> currentNotReadyKeys = new HashSet<>();

        List<AlertViolation> result = new ArrayList<>();
        for (Map<String, Object> node : allNodes) {
            if ("Ready".equals(node.get("status"))) {
                continue;
            }
            String nodeName = (String) node.get("name");
            currentNotReadyKeys.add(nodeName);

            Instant firstSeen  = NODE_NOT_READY_FIRST_SEEN.computeIfAbsent(nodeName, k -> now);
            long notReadySecs  = now.getEpochSecond() - firstSeen.getEpochSecond();

            if (durationSec <= 0 || notReadySecs >= durationSec) {
                String message = durationSec > 0
                        ? String.format("节点 %s 已持续非 Ready %ds，超过阈值 %ds（当前状态: %s）",
                                nodeName, notReadySecs, durationSec, node.get("status"))
                        : String.format("节点 %s 状态异常: %s", nodeName, node.get("status"));
                result.add(new AlertViolation(nodeName, "Node", "", message));
            }
        }

        // 清理已恢复 Ready 状态节点的记录，防止内存泄漏
        NODE_NOT_READY_FIRST_SEEN.keySet().retainAll(currentNotReadyKeys);

        return result;
    }

    // ──────────────────────────────────────────────────────────────────────
    // OOM_KILLED
    // ──────────────────────────────────────────────────────────────────────

    private List<AlertViolation> checkOomKilled() {
        List<AlertViolation> result = new ArrayList<>();
        try {
            for (String podName : k8sClientFacade.findOomKilledPodNames(k8sClientHolder.getEffectiveNamespace())) {
                result.add(new AlertViolation(podName, "Pod", k8sClientHolder.getEffectiveNamespace(),
                        "Pod 容器发生 OOMKilled"));
            }
        } catch (Exception e) {
            // K8s API 调用失败时抛出异常，由 evaluateRule 的 catch 捕获并记录 warn；
            // 不返回空列表，防止告警引擎误判"无违规"并自动解除已触发的告警事件（假恢复）。
            log.warn("[AlertEval] 获取 OOMKilled Pod 失败，跳过本次 OOM_KILLED 规则评估: {}",
                    e.getMessage());
            throw new IllegalStateException("OOMKilled Pod 查询失败，跳过评估", e);
        }
        return result;
    }

    // ──────────────────────────────────────────────────────────────────────
    // JOB_FAILED
    // ──────────────────────────────────────────────────────────────────────

    private List<AlertViolation> checkJobFailed() {
        List<AlertViolation> result = new ArrayList<>();
        try {
            for (String jobName : k8sClientFacade.findFailedJobNames(k8sClientHolder.getEffectiveNamespace())) {
                result.add(new AlertViolation(jobName, "Job", k8sClientHolder.getEffectiveNamespace(),
                        "Job 存在失败记录且未成功完成"));
            }
        } catch (Exception e) {
            // 同 checkOomKilled，K8s API 失败时抛出，防止假恢复
            log.warn("[AlertEval] 获取失败 Job 列表失败，跳过本次 JOB_FAILED 规则评估: {}",
                    e.getMessage());
            throw new IllegalStateException("失败 Job 查询失败，跳过评估", e);
        }
        return result;
    }

    // ──────────────────────────────────────────────────────────────────────
    // MEMORY_HIGH — 节点内存使用率百分比（需 Metrics Server）
    // ──────────────────────────────────────────────────────────────────────

    /**
     * 功能说明：检查节点内存使用率是否超过阈值（需 Kubernetes Metrics Server）
     * <p>阈值含义：使用率百分比（0-100），如 85 表示 85%。</p>
     *
     * @param rule 告警规则（threshold 单位：百分比 0-100）
     * @return 违规的节点列表
     */
    private List<AlertViolation> checkMemoryHigh(AlertRuleEntity rule) {
        double thresholdPct = rule.getThreshold() != null ? rule.getThreshold().doubleValue() : 85.0;
        List<AlertViolation> result = new ArrayList<>();

        // 使用 allocatable（可分配量）而非 capacity（物理总量），语义更准确
        List<Map<String, Object>> nodeList;
        List<Map<String, Object>> nodeMetrics;
        try {
            nodeList = k8sMetricsClient.listNodes();
            nodeMetrics = k8sMetricsClient.listNodeMetrics();
        } catch (Exception e) {
            // K8s API 故障时抛出，由 evaluateRule 的 catch 捕获并 warn；
            // 不返回空列表，防止已触发的 MEMORY_HIGH 告警被错误自动恢复（假恢复）。
            log.warn("[AlertEval] 获取节点指标失败，跳过本次 MEMORY_HIGH 规则评估: {}", e.getMessage());
            throw new IllegalStateException("节点指标查询失败，跳过评估", e);
        }
        Map<String, Long> allocatableIndex = new HashMap<>();
        for (Map<String, Object> node : nodeList) {
            @SuppressWarnings("unchecked")
            Map<String, String> allocatable = (Map<String, String>) node.get("allocatable");
            if (allocatable != null) {
                long allocMiB = parseMemoryToMiB(allocatable.get("memory"));
                if (allocMiB > 0) {
                    allocatableIndex.put((String) node.get("name"), allocMiB);
                }
            }
        }

        for (Map<String, Object> m : nodeMetrics) {
            String nodeName    = (String) m.get("name");
            long   usageMiB    = parseMemoryToMiB((String) m.get("memoryUsage"));
            Long   allocMiB    = allocatableIndex.get(nodeName);
            if (usageMiB <= 0 || allocMiB == null || allocMiB == 0) { continue; }

            double pct = (double) usageMiB / allocMiB * 100.0;
            if (pct >= thresholdPct) {
                result.add(new AlertViolation(nodeName, "Node", "",
                        String.format("节点内存使用率 %.1f%% 超过阈值 %.1f%%", pct, thresholdPct)));
            }
        }
        return result;
    }

    // ──────────────────────────────────────────────────────────────────────
    // GPU_TEMP_HIGH — GPU 温度（需 DCGM Exporter DaemonSet）
    // ──────────────────────────────────────────────────────────────────────

    /**
     * 功能说明：检查节点 GPU 温度是否超过阈值（需集群安装 DCGM Exporter）
     * <p>阈值含义：温度摄氏度（°C），如 85 表示 85°C。<br>
     * 若 DCGM Exporter 未安装（Pod 找不到），方法返回空列表，不触发任何告警。</p>
     *
     * @param rule 告警规则（threshold 单位：°C）
     * @return 违规的节点列表
     */
    private List<AlertViolation> checkGpuTempHigh(AlertRuleEntity rule) {
        double thresholdC = rule.getThreshold() != null ? rule.getThreshold().doubleValue() : 85.0;
        List<AlertViolation> result = new ArrayList<>();

        Map<String, Double> gpuTemps;
        try {
            gpuTemps = gpuMetricsClient.listNodeGpuMaxTemperatures(k8sClientHolder.getEffectiveNamespace());
        } catch (Exception e) {
            // DCGM Exporter 不可用时抛出，防止已触发的 GPU_TEMP_HIGH 告警被自动恢复（假恢复）。
            // 与 MEMORY_HIGH、NODE_NOT_READY 保持一致的异常处理语义。
            log.warn("[AlertEval] 获取 GPU 温度失败，跳过本次 GPU_TEMP_HIGH 规则评估: {}", e.getMessage());
            throw new IllegalStateException("GPU 温度查询失败，跳过评估", e);
        }
        if (gpuTemps.isEmpty()) {
            // 无 GPU 节点或 DCGM 未暴露数据：跳过评估，不自动 resolve 已触发的告警
            log.debug("[AlertEval] GPU 温度数据为空（DCGM 可能未就绪），跳过 GPU_TEMP_HIGH 评估");
            throw new IllegalStateException("GPU 温度数据为空，跳过评估（DCGM 可能未就绪）");
        }
        for (Map.Entry<String, Double> entry : gpuTemps.entrySet()) {
            String nodeName = entry.getKey();
            double temp     = entry.getValue();
            if (temp >= thresholdC) {
                result.add(new AlertViolation(nodeName, "Node", "",
                        String.format("节点 GPU 最高温度 %.1f°C 超过阈值 %.1f°C", temp, thresholdC)));
            }
        }
        return result;
    }

    // ──────────────────────────────────────────────────────────────────────
    // 内部工具方法
    // ──────────────────────────────────────────────────────────────────────

    private void fireAlert(AlertRuleEntity rule, AlertViolation violation) {
        AlertEventEntity event = new AlertEventEntity();
        event.setRuleId(rule.getId());
        event.setRuleName(rule.getName());
        event.setLevel(rule.getLevel());
        event.setTargetName(violation.targetName());
        event.setTargetType(violation.targetType());
        event.setNamespace(violation.namespace());
        event.setMessage(violation.message());
        event.setStatus("firing");
        event.setFiredAt(new Date());
        alertEventDaoService.insert(event);
        log.info("[AlertEval] 告警触发: rule={}, target={}/{}, 内容: {}",
                rule.getName(), violation.targetType(), violation.targetName(), violation.message());
    }

    /**
     * 生成告警事件去重键，格式为 {@code targetType:targetName@namespace}。
     *
     * <p>注意：引入 {@code targetType} 后，历史 {@code alert_event} 记录若 {@code target_type}
     * 为 NULL 或空字符串，其 key 将与新产生的告警 key 不匹配，可能造成短暂的重复 firing。
     * 线上如有历史数据问题，可执行以下 SQL 补填后再重启告警评估：
     * <pre>UPDATE alert_event SET target_type = 'Pod' WHERE target_type IS NULL AND rule_id IN (
     *   SELECT id FROM alert_rule WHERE rule_type IN ('RESTART_LIMIT','POD_PENDING','OOM_KILLED'));</pre>
     * </p>
     */
    private String eventKey(String targetName, String namespace, String targetType) {
        return (targetType != null ? targetType : "") + ":" + targetName + "@" + (namespace != null ? namespace : "");
    }

    /**
     * 功能说明：将 K8s Quantity 格式的内存字符串转换为 MiB 数值
     * <p>支持 K8s 完整的二进制（Ki/Mi/Gi/Ti/Pi/Ei）和十进制（k/M/G/T/P/E）后缀，
     * 以及裸字节数值。</p>
     *
     * @param value K8s Quantity 字符串，如 "2Gi"、"512Mi"、"1024Ki"
     * @return MiB 数值，解析失败返回 0
     */
    private long parseMemoryToMiB(String value) {
        if (value == null || value.isEmpty()) {
            return 0;
        }
        try {
            // 二进制后缀（1024 进制）
            if (value.endsWith("Ei")) { return Long.parseLong(value.replace("Ei", "")) * 1024L * 1024 * 1024 * 1024; }
            if (value.endsWith("Pi")) { return Long.parseLong(value.replace("Pi", "")) * 1024L * 1024 * 1024; }
            if (value.endsWith("Ti")) { return Long.parseLong(value.replace("Ti", "")) * 1024L * 1024; }
            if (value.endsWith("Gi")) { return Long.parseLong(value.replace("Gi", "")) * 1024L; }
            if (value.endsWith("Mi")) { return Long.parseLong(value.replace("Mi", "")); }
            if (value.endsWith("Ki")) { return Long.parseLong(value.replace("Ki", "")) / 1024; }
            // 十进制后缀（1000 进制）
            if (value.endsWith("E"))  { return Long.parseLong(value.replace("E", ""))  * 1_000_000_000_000L / (1024L * 1024); }
            if (value.endsWith("P"))  { return Long.parseLong(value.replace("P", ""))  * 1_000_000_000L / (1024L * 1024); }
            if (value.endsWith("T"))  { return Long.parseLong(value.replace("T", ""))  * 1_000_000L / (1024L * 1024); }
            if (value.endsWith("G"))  { return Long.parseLong(value.replace("G", ""))  * 1_000_000_000L / (1024L * 1024); }
            if (value.endsWith("M"))  { return Long.parseLong(value.replace("M", ""))  * 1_000_000L / (1024L * 1024); }
            if (value.endsWith("k"))  { return Long.parseLong(value.replace("k", ""))  * 1000L / (1024L * 1024); }
            // 裸字节数
            return Long.parseLong(value) / (1024L * 1024);
        } catch (NumberFormatException e) {
            log.debug("[AlertEval] 无法解析内存量: {}", value);
            return 0;
        }
    }
}
