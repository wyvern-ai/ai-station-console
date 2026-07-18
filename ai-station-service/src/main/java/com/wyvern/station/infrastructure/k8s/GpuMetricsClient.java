package com.wyvern.station.infrastructure.k8s;

import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.http.HttpClient;
import io.fabric8.kubernetes.client.http.HttpRequest;
import io.fabric8.kubernetes.client.http.HttpResponse;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 功能说明：GPU 指标采集客户端
 * <p>通过 K8s API Pod Proxy 访问 DCGM Exporter（DaemonSet）的 /metrics 端点，
 * 解析 Prometheus 文本格式中的 GPU 温度指标 {@code DCGM_FI_DEV_GPU_TEMP}。</p>
 *
 * <p>多节点并行采集：对每个 DCGM Exporter Pod 并发发起 HTTP 请求，
 * 避免串行逐节点等待导致的评估延迟。</p>
 *
 * <p>若集群未安装 DCGM Exporter（label {@code app=dcgm-exporter} 找不到 Pod），
 * 方法将静默返回空 Map，不影响其他告警规则的评估。</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GpuMetricsClient {

    private static final String DCGM_APP_LABEL    = "app";
    private static final String DCGM_APP_VALUE    = "dcgm-exporter";
    private static final int    DCGM_METRICS_PORT = 9400;
    /** Prometheus 温度指标名称（大/小写均兼容） */
    private static final String GPU_TEMP_METRIC   = "dcgm_fi_dev_gpu_temp";
    /** Pod Proxy 请求超时（秒） */
    private static final int    PROXY_TIMEOUT_SEC = 5;
    /**
     * 并行采集线程池：I/O 密集型，上限 16 以免超出 Fabric8 连接池。
     * 实例级字段（非 static）以便通过 @PreDestroy 正确关闭，避免应用停机时线程泄漏。
     */
    private final ExecutorService gpuFetchExecutor = new ThreadPoolExecutor(
            4, 16, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(64),
            r -> {
                Thread t = new Thread(r, "gpu-metrics-fetch");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    private final K8sClientHolder clientHolder;

    /**
     * 功能说明：Spring 容器关闭时优雅关闭 GPU 指标采集线程池
     */
    @PreDestroy
    public void destroy() {
        gpuFetchExecutor.shutdown();
        try {
            if (!gpuFetchExecutor.awaitTermination(PROXY_TIMEOUT_SEC + 1L, TimeUnit.SECONDS)) {
                gpuFetchExecutor.shutdownNow();
                log.warn("[GpuMetrics] 线程池未在超时内优雅关闭，已强制终止");
            }
        } catch (InterruptedException e) {
            gpuFetchExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 功能说明：并行采集指定命名空间内所有 GPU 节点的最高温度
     * <p>对每个 DCGM Exporter Pod 并发发起 HTTP 请求，总等待时间 = max(单次 Pod 延迟)
     * 而非 sum(所有 Pod 延迟)。</p>
     *
     * @param namespace 要扫描的命名空间（通常为 dcgm-exporter 所在 namespace）
     * @return 节点名 -> 该节点 GPU 最高温度（°C）的映射；DCGM 未安装则返回空 Map
     */
    public Map<String, Double> listNodeGpuMaxTemperatures(String namespace) {
        Map<String, Double> result = new ConcurrentHashMap<>();
        try {
            KubernetesClient k8sClient = clientHolder.getClient();
            List<Pod> dcgmPods = k8sClient.pods()
                    .inNamespace(namespace)
                    .withLabel(DCGM_APP_LABEL, DCGM_APP_VALUE)
                    .list().getItems();

            if (dcgmPods.isEmpty()) {
                log.debug("[GpuMetrics] 未发现 DCGM Exporter（label {}={}），跳过 GPU 温度采集",
                        DCGM_APP_LABEL, DCGM_APP_VALUE);
                return result;
            }

            // 并行采集：为每个 Pod 提交独立任务，避免串行等待的叠加延迟
            List<CompletableFuture<Void>> futures = dcgmPods.stream()
                    .filter(pod -> pod.getMetadata() != null
                            && pod.getMetadata().getName() != null
                            && pod.getSpec() != null
                            && pod.getSpec().getNodeName() != null)
                    .map(pod -> {
                        String podName  = pod.getMetadata().getName();
                        String nodeName = pod.getSpec().getNodeName();
                        return CompletableFuture.runAsync(() -> {
                            try {
                                String metricsText = fetchPodProxyMetrics(namespace, podName, DCGM_METRICS_PORT);
                                if (metricsText == null) {
                                    return;
                                }
                                double maxTemp = parseMaxGpuTemperature(metricsText);
                                if (maxTemp >= 0) {
                                    result.merge(nodeName, maxTemp, Math::max);
                                    log.debug("[GpuMetrics] 节点 {} GPU 最高温度: {}°C", nodeName, maxTemp);
                                }
                            } catch (Exception e) {
                                log.debug("[GpuMetrics] 采集节点 GPU 温度失败: node={}, pod={}: {}",
                                        nodeName, podName, e.getMessage());
                            }
                        }, gpuFetchExecutor);
                    })
                    .toList();

            // 等待所有并行任务完成；超时后 cancel 未完成任务，避免慢节点持续占用线程
            CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
            try {
                allOf.get(PROXY_TIMEOUT_SEC + 2L, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                // 取消所有未完成的采集任务，释放线程池资源
                futures.forEach(f -> f.cancel(true));
                int doneCount = (int) futures.stream().filter(CompletableFuture::isDone).count();
                log.warn("[GpuMetrics] GPU 温度并行采集超时，已完成 {}/{} 个节点（Pod）的采集，已 cancel 剩余任务",
                        doneCount, futures.size());
            }
        } catch (Exception e) {
            log.warn("[GpuMetrics] GPU 温度采集失败", e);
        }
        return result;
    }

    /**
     * 功能说明：通过 K8s API Pod Proxy 端点拉取 Prometheus 格式指标文本
     *
     * <p>等价于：{@code GET /api/v1/namespaces/{ns}/pods/{pod}:{port}/proxy/metrics}</p>
     *
     * @param namespace K8s 命名空间
     * @param podName   目标 Pod 名称
     * @param port      指标暴露端口
     * @return Prometheus text 格式的原始文本，访问失败时返回 null
     */
    private String fetchPodProxyMetrics(String namespace, String podName, int port) throws Exception {
        KubernetesClient k8sClient = clientHolder.getClient();
        String masterUrl = k8sClient.getMasterUrl().toString();
        if (!masterUrl.endsWith("/")) {
            masterUrl += "/";
        }
        String url = String.format("%sapi/v1/namespaces/%s/pods/%s:%d/proxy/metrics",
                masterUrl, namespace, podName, port);

        HttpClient httpClient = k8sClient.getHttpClient();
        HttpRequest request = httpClient.newHttpRequestBuilder()
                .uri(url)
                .build();

        HttpResponse<String> response = httpClient
                .sendAsync(request, String.class)
                .get(PROXY_TIMEOUT_SEC, TimeUnit.SECONDS);
        if (response.code() != 200) {
            log.debug("[GpuMetrics] Pod Proxy 非 200 响应: code={}, pod={}", response.code(), podName);
            return null;
        }
        return response.body();
    }

    /**
     * 功能说明：从 Prometheus text 格式中解析所有 GPU 的最高温度
     *
     * <p>匹配行示例：{@code DCGM_FI_DEV_GPU_TEMP{gpu="0",UUID="..."} 65}</p>
     *
     * @param metricsText Prometheus 原始文本
     * @return 最高温度（°C），若未找到任何温度行则返回 -1
     */
    private double parseMaxGpuTemperature(String metricsText) {
        double maxTemp = -1;
        for (String line : metricsText.split("\n")) {
            String lower = line.trim().toLowerCase();
            if (!lower.startsWith(GPU_TEMP_METRIC)) {
                continue;
            }
            // Prometheus 格式：metric_name{labels} value [timestamp]
            int valueStart = line.lastIndexOf('}');
            if (valueStart < 0) {
                continue;
            }
            String[] parts = line.substring(valueStart + 1).trim().split("\\s+");
            if (parts.length == 0) {
                continue;
            }
            try {
                double temp = Double.parseDouble(parts[0]);
                if (temp > maxTemp) {
                    maxTemp = temp;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return maxTemp;
    }
}
