package com.wyvern.station.infrastructure.k8s;

import io.fabric8.kubernetes.api.model.Container;
import io.fabric8.kubernetes.api.model.ContainerStatus;
import io.fabric8.kubernetes.api.model.ContainerStateTerminated;
import io.fabric8.kubernetes.api.model.Namespace;
import io.fabric8.kubernetes.api.model.Node;
import io.fabric8.kubernetes.api.model.NodeCondition;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.Quantity;
import io.fabric8.kubernetes.api.model.metrics.v1beta1.NodeMetrics;
import io.fabric8.kubernetes.api.model.metrics.v1beta1.PodMetrics;
import io.fabric8.kubernetes.client.KubernetesClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 功能说明：Kubernetes Metrics API 客户端
 * <p>通过 Fabric8 调用 Metrics Server API，获取节点和 Pod 的 CPU/内存使用数据</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class K8sMetricsClient {

    private final K8sClientHolder clientHolder;

    private KubernetesClient k8s() {
        return clientHolder.getClient();
    }

    /**
     * 功能说明：K3s 是否已连接
     *
     * <p>供各方法入口快速判断，未连接时直接返回空结果，不触发 K8s 调用，不产生 WARN/ERROR 日志。</p>
     *
     * @return 已连接返回 {@code true}
     */
    private boolean isConnected() {
        return clientHolder.isConnected();
    }

    /**
     * 功能说明：获取所有节点列表及其状态
     *
     * @return 节点信息列表；K3s 未连接时返回空列表
     */
    public List<Map<String, Object>> listNodes() {
        if (!isConnected()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            KubernetesClient k8sClient = k8s();
            List<Node> nodes = k8sClient.nodes().list().getItems();
            for (Node node : nodes) {
                if (node.getMetadata() == null) {
                    continue;
                }
                String name = node.getMetadata().getName();
                String status = resolveNodeStatus(node);
                Map<String, String> capacity = node.getStatus() != null
                        ? convertQuantityMap(node.getStatus().getCapacity()) : Map.of();
                Map<String, String> allocatable = node.getStatus() != null
                        ? convertQuantityMap(node.getStatus().getAllocatable()) : Map.of();
                String creationTime = node.getMetadata().getCreationTimestamp();
                Map<String, String> labels = node.getMetadata().getLabels();

                result.add(Map.of(
                        "name", name,
                        "status", status,
                        "capacity", capacity,
                        "allocatable", allocatable,
                        "creationTime", Optional.ofNullable(creationTime).orElse(""),
                        "labels", Optional.ofNullable(labels).orElse(Map.of())
                ));
            }
        } catch (Exception e) {
            log.error("[K8sMetrics] 获取节点列表失败", e);
        }
        return result;
    }

    /**
     * 功能说明：获取所有节点的 CPU/内存使用指标
     *
     * @return 节点指标列表；K3s 未连接时返回空列表
     */
    public List<Map<String, Object>> listNodeMetrics() {
        if (!isConnected()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            List<NodeMetrics> metricsList = k8s().top().nodes().metrics().getItems();
            for (NodeMetrics metrics : metricsList) {
                if (metrics.getMetadata() == null) {
                    continue;
                }
                String name = metrics.getMetadata().getName();
                Map<String, io.fabric8.kubernetes.api.model.Quantity> usage =
                        metrics.getUsage() != null ? metrics.getUsage() : Map.of();
                String cpuUsage = usage.containsKey("cpu") ? usage.get("cpu").toString() : "0";
                String memUsage = usage.containsKey("memory") ? usage.get("memory").toString() : "0";
                result.add(Map.of(
                        "name", name,
                        "cpuUsage", cpuUsage,
                        "memoryUsage", memUsage
                ));
            }
        } catch (Exception e) {
            log.error("[K8sMetrics] 获取节点指标失败", e);
        }
        return result;
    }

    /**
     * 功能说明：获取指定命名空间下 Pod 的 CPU/内存聚合指标
     * <p>多容器 Pod 的 CPU 和内存使用量按容器求和，返回 Pod 级别的汇总值，
     * 避免多容器场景下指标相互覆盖。CPU 单位为毫核（m），内存单位为 Ki。</p>
     *
     * @param namespace 命名空间，null 表示所有命名空间
     * @return Pod 级别聚合指标列表；K3s 未连接时返回空列表
     */
    public List<Map<String, Object>> listPodMetrics(String namespace) {
        if (!isConnected()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            KubernetesClient k8sClient = k8s();
            List<PodMetrics> metricsList;
            if (namespace != null) {
                metricsList = k8sClient.top().pods().inNamespace(namespace).metrics().getItems();
            } else {
                // Fabric8 6.x PodMetricOperation 仅 Namespaceable#inNamespace，无 inAnyNamespace；按命名空间聚合
                metricsList = new ArrayList<>();
                List<Namespace> namespaces = k8sClient.namespaces().list().getItems();
                for (Namespace ns : namespaces) {
                    if (ns.getMetadata() == null || ns.getMetadata().getName() == null) {
                        continue;
                    }
                    metricsList.addAll(
                            k8sClient.top().pods().inNamespace(ns.getMetadata().getName()).metrics().getItems());
                }
            }
            for (PodMetrics pm : metricsList) {
                if (pm.getMetadata() == null) {
                    continue;
                }
                String podName = pm.getMetadata().getName();
                String ns = pm.getMetadata().getNamespace();

                // 聚合所有容器的 CPU（毫核）和内存（Ki）使用量
                long totalCpuMillis = 0;
                long totalMemKi = 0;
                if (pm.getContainers() != null) {
                    for (io.fabric8.kubernetes.api.model.metrics.v1beta1.ContainerMetrics container
                            : pm.getContainers()) {
                        Map<String, io.fabric8.kubernetes.api.model.Quantity> usage =
                                container.getUsage() != null ? container.getUsage() : Map.of();
                        if (usage.containsKey("cpu")) {
                            totalCpuMillis += parseCpuToMillis(usage.get("cpu").toString());
                        }
                        if (usage.containsKey("memory")) {
                            totalMemKi += parseMemToKi(usage.get("memory").toString());
                        }
                    }
                }

                Map<String, Object> podMetrics = new HashMap<>();
                podMetrics.put("podName", podName);
                podMetrics.put("namespace", ns);
                podMetrics.put("cpuUsage", totalCpuMillis + "m");
                podMetrics.put("memoryUsage", totalMemKi + "Ki");
                result.add(podMetrics);
            }
        } catch (Exception e) {
            log.error("[K8sMetrics] 获取 Pod 指标失败", e);
        }
        return result;
    }

    /**
     * 功能说明：将 Kubernetes CPU Quantity 字符串解析为毫核（millicores）
     * <p>支持格式：毫核（"250m"→250）、纳核（"1000000000n"→1000）、整核（"2"→2000）。</p>
     *
     * @param cpu CPU 量字符串，如 "250m"、"1"、"500000000n"
     * @return 毫核数值；解析失败返回 0
     */
    private long parseCpuToMillis(String cpu) {
        if (cpu == null || cpu.isEmpty()) {
            return 0;
        }
        try {
            if (cpu.endsWith("m")) {
                return Long.parseLong(cpu.substring(0, cpu.length() - 1));
            }
            if (cpu.endsWith("n")) {
                return Long.parseLong(cpu.substring(0, cpu.length() - 1)) / 1_000_000;
            }
            return Long.parseLong(cpu) * 1000;
        } catch (NumberFormatException e) {
            log.debug("[K8sMetrics] 无法解析 CPU 量: {}", cpu);
            return 0;
        }
    }

    /**
     * 功能说明：将 Kubernetes 内存 Quantity 字符串解析为 KiB
     * <p>支持二进制单位（Ki/Mi/Gi/Ti）和十进制单位（k/M/G），
     * 无后缀时视为字节数转换为 KiB；解析失败返回 0。</p>
     *
     * @param mem 内存量字符串，如 "512Ki"、"1Gi"、"1048576"
     * @return KiB 数值；解析失败返回 0
     */
    private long parseMemToKi(String mem) {
        if (mem == null || mem.isEmpty()) {
            return 0;
        }
        try {
            if (mem.endsWith("Ki")) { return Long.parseLong(mem.replace("Ki", "")); }
            if (mem.endsWith("Mi")) { return Long.parseLong(mem.replace("Mi", "")) * 1024; }
            if (mem.endsWith("Gi")) { return Long.parseLong(mem.replace("Gi", "")) * 1024 * 1024; }
            if (mem.endsWith("Ti")) { return Long.parseLong(mem.replace("Ti", "")) * 1024 * 1024 * 1024; }
            if (mem.endsWith("k"))  { return Long.parseLong(mem.replace("k", "")) * 1000 / 1024; }
            if (mem.endsWith("M"))  { return Long.parseLong(mem.replace("M", "")) * 1000_000 / 1024; }
            if (mem.endsWith("G"))  { return Long.parseLong(mem.replace("G", "")) * 1000_000_000L / 1024; }
            return Long.parseLong(mem) / 1024;
        } catch (NumberFormatException e) {
            log.debug("[K8sMetrics] 无法解析内存量: {}", mem);
            return 0;
        }
    }

    /**
     * 功能说明：获取指定命名空间下的 Pod 列表及状态
     *
     * @param namespace 命名空间，null 表示所有命名空间
     * @return Pod 信息列表；K3s 未连接时返回空列表
     */
    public List<Map<String, Object>> listPodStatus(String namespace) {
        if (!isConnected()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            KubernetesClient k8sClient = k8s();
            List<Pod> pods;
            if (namespace != null) {
                pods = k8sClient.pods().inNamespace(namespace).list().getItems();
            } else {
                pods = k8sClient.pods().inAnyNamespace().list().getItems();
            }
            for (Pod pod : pods) {
                if (pod.getMetadata() == null) {
                    continue;
                }
                String name = pod.getMetadata().getName();
                String ns = pod.getMetadata().getNamespace();
                String phase = pod.getStatus() != null && pod.getStatus().getPhase() != null
                        ? pod.getStatus().getPhase() : "Unknown";
                int restartCount = 0;
                String lastRestartTime = null;
                if (pod.getStatus() != null && pod.getStatus().getContainerStatuses() != null) {
                    List<ContainerStatus> statuses = pod.getStatus().getContainerStatuses();
                    restartCount = statuses.stream()
                            .mapToInt(cs -> cs.getRestartCount() != null ? cs.getRestartCount() : 0)
                            .sum();
                    // 取最近一次容器终止时间（lastState.terminated.finishedAt），用于时间窗口告警
                    lastRestartTime = statuses.stream()
                            .map(cs -> cs.getLastState() != null ? cs.getLastState().getTerminated() : null)
                            .filter(t -> t != null && t.getFinishedAt() != null)
                            .max(Comparator.comparing(ContainerStateTerminated::getFinishedAt))
                            .map(ContainerStateTerminated::getFinishedAt)
                            .orElse(null);
                }
                Map<String, String> labels = pod.getMetadata().getLabels();
                String nodeName = pod.getSpec() != null ? pod.getSpec().getNodeName() : null;

                // 从容器 spec 聚合 CPU/内存 Limit 和 GPU 请求数
                long totalCpuLimitMillis = 0;
                long totalMemLimitKi = 0;
                long totalGpu = 0;
                if (pod.getSpec() != null && pod.getSpec().getContainers() != null) {
                    for (Container container : pod.getSpec().getContainers()) {
                        if (container.getResources() == null) {
                            continue;
                        }
                        Map<String, Quantity> limits = container.getResources().getLimits();
                        if (limits != null) {
                            if (limits.containsKey("cpu")) {
                                totalCpuLimitMillis += parseCpuToMillis(limits.get("cpu").toString());
                            }
                            if (limits.containsKey("memory")) {
                                totalMemLimitKi += parseMemToKi(limits.get("memory").toString());
                            }
                        }
                        // GPU 从 requests 读取（K8s 中 GPU requests == limits）
                        Map<String, Quantity> requests = container.getResources().getRequests();
                        if (requests != null) {
                            for (Map.Entry<String, Quantity> entry : requests.entrySet()) {
                                if (entry.getKey().toLowerCase().contains("gpu")) {
                                    try {
                                        totalGpu += Long.parseLong(entry.getValue().getAmount());
                                    } catch (NumberFormatException ignored) {
                                        log.debug("[K8sMetrics] 无法解析 GPU 数量: {}", entry.getValue());
                                    }
                                }
                            }
                        }
                    }
                }

                Map<String, Object> podInfo = new HashMap<>();
                podInfo.put("name", name);
                podInfo.put("namespace", ns);
                podInfo.put("phase", phase);
                podInfo.put("restartCount", restartCount);
                podInfo.put("nodeName", Optional.ofNullable(nodeName).orElse(""));
                podInfo.put("labels", Optional.ofNullable(labels).orElse(Map.of()));
                if (lastRestartTime != null) {
                    podInfo.put("lastRestartTime", lastRestartTime);
                }
                if (totalCpuLimitMillis > 0) {
                    podInfo.put("cpuLimit", totalCpuLimitMillis + "m");
                }
                if (totalMemLimitKi > 0) {
                    podInfo.put("memoryLimit", totalMemLimitKi + "Ki");
                }
                if (totalGpu > 0) {
                    podInfo.put("gpuCount", (int) totalGpu);
                }
                result.add(podInfo);
            }
        } catch (Exception e) {
            log.error("[K8sMetrics] 获取 Pod 状态失败", e);
        }
        return result;
    }

    /**
     * 功能说明：获取集群中拥有 GPU 资源的节点列表及 GPU 分配信息
     * <p>通过节点 allocatable 字段中包含 "gpu" 关键字的资源判断是否为 GPU 节点</p>
     *
     * @return GPU 节点信息列表（含节点名、状态、GPU 总量、GPU 标签等）；K3s 未连接时返回空列表
     */
    public List<Map<String, Object>> listGpuNodes() {
        if (!isConnected()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            List<Node> nodes = k8s().nodes().list().getItems();
            for (Node node : nodes) {
                if (node.getStatus() == null || node.getStatus().getAllocatable() == null) {
                    continue;
                }
                // gpuAllocatable: 来自 allocatable（K8s 可调度量，扣除系统保留）
                long gpuAllocatable = 0;
                String gpuKey = null;
                for (Map.Entry<String, io.fabric8.kubernetes.api.model.Quantity> entry
                        : node.getStatus().getAllocatable().entrySet()) {
                    if (entry.getKey().toLowerCase().contains("gpu")) {
                        try {
                            long qty = Long.parseLong(entry.getValue().getAmount());
                            if (qty > gpuAllocatable) {
                                gpuAllocatable = qty;
                                gpuKey = entry.getKey();
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
                if (gpuAllocatable <= 0) {
                    continue;
                }
                // gpuTotal: 来自 capacity（节点物理 GPU 总数），比 allocatable 更能反映硬件实际数量
                long gpuTotal = gpuAllocatable;
                if (node.getStatus().getCapacity() != null && gpuKey != null
                        && node.getStatus().getCapacity().containsKey(gpuKey)) {
                    try {
                        gpuTotal = Long.parseLong(node.getStatus().getCapacity().get(gpuKey).getAmount());
                    } catch (NumberFormatException ignored) {
                    }
                }
                Map<String, Object> nodeInfo = new HashMap<>();
                nodeInfo.put("name", node.getMetadata().getName());
                nodeInfo.put("status", resolveNodeStatus(node));
                // 用 int 存储，避免 Long/Integer 类型歧义
                nodeInfo.put("gpuTotal", (int) gpuTotal);
                nodeInfo.put("gpuAllocatable", (int) gpuAllocatable);
                nodeInfo.put("gpuKey", gpuKey != null ? gpuKey : "gpu");
                nodeInfo.put("labels", Optional.ofNullable(node.getMetadata().getLabels()).orElse(Map.of()));
                result.add(nodeInfo);
            }
        } catch (Exception e) {
            log.error("[K8sMetrics] 获取 GPU 节点列表失败", e);
        }
        return result;
    }

    /**
     * 功能说明：解析节点就绪状态
     * <p>读取节点 Conditions 中 type=Ready 的条目，Status 为 "True" 返回 "Ready"，
     * 否则返回 "NotReady"；无法判断时返回 "Unknown"。</p>
     *
     * @param node Fabric8 Node 对象
     * @return "Ready" / "NotReady" / "Unknown"
     */
    private String resolveNodeStatus(Node node) {
        if (node.getStatus() == null || node.getStatus().getConditions() == null) {
            return "Unknown";
        }
        return node.getStatus().getConditions().stream()
                .filter(c -> "Ready".equals(c.getType()))
                .findFirst()
                .map(NodeCondition::getStatus)
                .map(s -> "True".equals(s) ? "Ready" : "NotReady")
                .orElse("Unknown");
    }

    /**
     * 功能说明：将 Kubernetes Quantity Map 转换为普通字符串 Map
     * <p>用于将节点 capacity / allocatable 的 Quantity 值统一序列化为字符串，便于前端展示。</p>
     *
     * @param quantityMap 原始 Quantity Map，可为 null
     * @return 字符串 Map；入参为 null 时返回空 Map
     */
    private Map<String, String> convertQuantityMap(Map<String, io.fabric8.kubernetes.api.model.Quantity> quantityMap) {
        if (quantityMap == null) {
            return Map.of();
        }
        Map<String, String> result = new HashMap<>();
        quantityMap.forEach((k, v) -> result.put(k, v.toString()));
        return result;
    }
}
