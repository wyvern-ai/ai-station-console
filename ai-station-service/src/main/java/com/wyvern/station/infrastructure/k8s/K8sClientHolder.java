package com.wyvern.station.infrastructure.k8s;

import com.wyvern.station.common.enumeration.K8sConnectModeEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.infrastructure.dao.K8sClusterDaoService;
import com.wyvern.station.infrastructure.dao.entity.K8sClusterEntity;
import com.wyvern.station.infrastructure.k8s.event.ActiveClusterChangedEvent;
import io.fabric8.kubernetes.client.Config;
import io.fabric8.kubernetes.client.ConfigBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 功能说明：Kubernetes 客户端持有器（多集群版）
 *
 * <p>持有 {@code clusterId -> KubernetesClient} 缓存；同一时刻仅保留一个活跃集群
 * ({@link #activeClusterId})，业务方通过 {@link #getClient()} / {@link #getClientIfPresent()}
 * 访问活跃集群客户端，切换集群时 {@link #activate(Long)} 完成：<br>
 * 1. 关闭旧活跃集群的客户端缓存（释放连接池、长轮询监听）；<br>
 * 2. 为新集群构建并验证客户端，写入缓存；<br>
 * 3. 原子性切换 activeClusterId；<br>
 * 4. 发布 {@link com.wyvern.station.infrastructure.k8s.event.ActiveClusterChangedEvent}
 *    供 WebSocket 端点批量关闭在途 Pod Exec/Log 会话，避免跨集群串流。</p>
 *
 * <p>启动时从 {@code k8s_cluster} 表读取 {@code active = true} 的记录；若不存在则以离线模式启动。</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 2.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class K8sClientHolder {

    private final K8sClusterDaoService clusterDaoService;
    private final ApplicationEventPublisher eventPublisher;

    /** 集群客户端缓存：仅缓存已成功连接的客户端；断开或失败的集群不在此 Map 中 */
    private final Map<Long, KubernetesClient> clients = new ConcurrentHashMap<>();

    /** 当前活跃集群 id；null 表示离线模式（无任何活跃集群或活跃集群未连接） */
    private final AtomicReference<Long> activeClusterId = new AtomicReference<>(null);

    /**
     * 功能说明：启动初始化
     *
     * <p>读取 k8s_cluster 表中 active = true 的集群并尝试连接；失败时仅记录日志，
     * 不抛异常（应用允许在离线模式下启动，由管理员在 UI 中修复连接参数）。</p>
     */
    @PostConstruct
    public void init() {
        Optional<K8sClusterEntity> activeOpt = clusterDaoService.findActive();
        if (activeOpt.isEmpty()) {
            log.info("[K8s] 未检测到活跃集群，以离线模式启动。请在系统设置-集群连接中添加集群后激活。");
            return;
        }
        K8sClusterEntity active = activeOpt.get();
        try {
            KubernetesClient client = buildClient(active);
            client.getKubernetesVersion(); // 验证连通性
            clients.put(active.getId(), client);
            activeClusterId.set(active.getId());
            log.info("[K8s] 启动时连接到活跃集群 [{}] 成功，MasterURL={}", active.getName(), client.getMasterUrl());
        } catch (Exception e) {
            logConnectFailure("启动时连接活跃集群 [" + active.getName() + "]，切换为离线模式", e);
        }
    }

    // ─────────────────────────── 活跃集群访问 ───────────────────────────

    /**
     * 功能说明：获取当前活跃集群的 KubernetesClient
     *
     * @return 已连接的活跃客户端
     * @throws HttpMessageException 503 K8S_NOT_CONNECTED，当无活跃客户端时
     */
    public KubernetesClient getClient() {
        KubernetesClient client = getClientIfPresent();
        if (client == null) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE,
                    CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        return client;
    }

    /**
     * 功能说明：返回当前活跃客户端，未连接时为 {@code null}（不抛异常）
     *
     * <p>供 WebSocket、定时任务等不便抛出 {@link HttpMessageException} 的场景使用。</p>
     *
     * @return 已连接时返回客户端；离线模式返回 {@code null}
     */
    public KubernetesClient getClientIfPresent() {
        Long id = activeClusterId.get();
        if (id == null) {
            return null;
        }
        return clients.get(id);
    }

    /**
     * 功能说明：当前是否存在已连接的活跃客户端
     *
     * @return true 表示已连接
     */
    public boolean isConnected() {
        return getClientIfPresent() != null;
    }

    /**
     * 功能说明：当前活跃集群 id
     *
     * @return 活跃集群主键，无活跃集群或未连接时返回 null
     */
    public Long getActiveClusterId() {
        return activeClusterId.get();
    }

    /**
     * 功能说明：当前活跃集群在控制台下的默认命名空间（与部署、Kaniko 构建 Job 一致）
     *
     * @return 活跃集群的 namespace，无活跃集群时回退为 "platform"
     */
    public String getEffectiveNamespace() {
        Long id = activeClusterId.get();
        if (id == null) {
            return "platform";
        }
        return clusterDaoService.findById(id)
                .map(K8sClusterEntity::getNamespace)
                .filter(StringUtils::hasText)
                .orElse("platform");
    }

    // ─────────────────────────── 连接生命周期 ───────────────────────────

    /**
     * 功能说明：对指定集群建立或重建客户端缓存（不改变活跃指针）
     *
     * <p>用于用户点击"连接"但该集群并非当前活跃集群的场景；也被 {@link #activate(Long)} 内部使用。</p>
     *
     * @param cluster 集群实体
     * @throws Exception 构建或连通性校验失败时抛出
     */
    public void connect(K8sClusterEntity cluster) throws Exception {
        KubernetesClient newClient = buildClient(cluster);
        try {
            newClient.getKubernetesVersion();
        } catch (Exception e) {
            closeQuietly(newClient);
            logConnectFailure("连接集群 [" + cluster.getName() + "] 校验 getKubernetesVersion 失败", e);
            throw e;
        }
        KubernetesClient old = clients.put(cluster.getId(), newClient);
        closeQuietly(old);
        log.info("[K8s] 已连接集群 [{}]: {}", cluster.getName(), newClient.getMasterUrl());
    }

    /**
     * 功能说明：切换活跃集群（先连后断，保证失败时旧连接仍可用）
     *
     * <p>步骤：<br>
     * 1. 为新集群构建 KubernetesClient 并调用 {@code getKubernetesVersion} 做连通性校验；<br>
     * 2. 校验通过后再原子性切换 activeClusterId 指向新集群，并关闭旧集群客户端；<br>
     * 3. 发布 {@link ActiveClusterChangedEvent} 通知 WebSocket 端点关闭旧集群的 Pod Exec/Log 会话。</p>
     *
     * <p>若新集群校验失败（TLS/401/超时等），方法抛出异常，旧活跃集群不受影响，调用方收到错误提示后
     * 仍可继续使用原集群，避免"尝试切换 -&gt; 失败 -&gt; 连旧集群也没了"的退化。</p>
     *
     * @param cluster 目标集群实体
     * @throws Exception 新集群构建或校验失败
     */
    public void activate(K8sClusterEntity cluster) throws Exception {
        Long oldId = activeClusterId.get();
        if (cluster == null || cluster.getId() == null) {
            throw new IllegalArgumentException("activate() 目标集群不能为空或无主键");
        }
        // ① 先建立并校验新客户端；失败直接抛出，不动旧连接
        KubernetesClient newClient = buildClient(cluster);
        try {
            newClient.getKubernetesVersion();
        } catch (Exception e) {
            closeQuietly(newClient);
            logConnectFailure("激活集群 [" + cluster.getName() + "] 校验 getKubernetesVersion 失败", e);
            throw e;
        }
        // ② 新客户端就绪后再切换活跃指针
        KubernetesClient previousSameId = clients.put(cluster.getId(), newClient);
        closeQuietly(previousSameId);
        activeClusterId.set(cluster.getId());
        // ③ 关闭旧集群（不同 id 的）客户端，释放 OkHttp 连接池
        if (oldId != null && !oldId.equals(cluster.getId())) {
            KubernetesClient oldClient = clients.remove(oldId);
            closeQuietly(oldClient);
        }
        eventPublisher.publishEvent(new ActiveClusterChangedEvent(this, oldId, cluster.getId()));
        log.info("[K8s] 活跃集群已切换: {} -> [{}]", oldId, cluster.getName());
    }

    /**
     * 功能说明：断开活跃集群（关闭客户端但保留活跃指针）
     *
     * <p>断开后 {@link #isConnected()} 返回 false；UI 状态变为 ERROR；
     * 用户可通过"连接"按钮重建连接，或切换到其他集群。</p>
     */
    public void disconnectActive() {
        Long id = activeClusterId.get();
        if (id == null) {
            return;
        }
        KubernetesClient old = clients.remove(id);
        closeQuietly(old);
        eventPublisher.publishEvent(new ActiveClusterChangedEvent(this, id, id));
        log.info("[K8s] 已断开活跃集群 (id={}) 的客户端会话", id);
    }

    /**
     * 功能说明：集群被删除时清理对应的客户端缓存
     *
     * @param clusterId 被删除集群的 id
     */
    public void onClusterRemoved(Long clusterId) {
        if (clusterId == null) {
            return;
        }
        KubernetesClient client = clients.remove(clusterId);
        closeQuietly(client);
        if (clusterId.equals(activeClusterId.get())) {
            activeClusterId.set(null);
            eventPublisher.publishEvent(new ActiveClusterChangedEvent(this, clusterId, null));
        }
    }

    /**
     * 功能说明：试连接指定集群参数，不落库、不入缓存（"测试连接"按钮用）
     *
     * @param cluster 待测试的集群参数（id 可为 null）
     * @return 连接成功时返回 K8s 版本字符串
     * @throws Exception 构建或连通性校验失败
     */
    public String testConnect(K8sClusterEntity cluster) throws Exception {
        KubernetesClient client = buildClient(cluster);
        try {
            return client.getKubernetesVersion().getGitVersion();
        } finally {
            closeQuietly(client);
        }
    }

    /**
     * 功能说明：容器关闭时优雅释放所有客户端资源
     */
    @PreDestroy
    public void destroy() {
        clients.values().forEach(this::closeQuietly);
        clients.clear();
    }

    // ─────────────────────────── 私有辅助 ───────────────────────────

    /**
     * 功能说明：根据集群实体构建 KubernetesClient（不执行 getKubernetesVersion 校验）
     */
    private KubernetesClient buildClient(K8sClusterEntity cluster) throws Exception {
        String namespace = StringUtils.hasText(cluster.getNamespace()) ? cluster.getNamespace() : "platform";
        if (K8sConnectModeEnum.KUBECONFIG.matches(cluster.getConnectMode())) {
            if (!StringUtils.hasText(cluster.getKubeconfigContent())) {
                throw new IllegalArgumentException("KUBECONFIG 模式下 kubeconfigContent 不能为空");
            }
            Config parsed = Config.fromKubeconfig(cluster.getKubeconfigContent());
            Config config = new ConfigBuilder(parsed).withNamespace(namespace).build();
            return new KubernetesClientBuilder().withConfig(config).build();
        }
        // MANUAL 模式
        if (!StringUtils.hasText(cluster.getMasterUrl())) {
            throw new IllegalArgumentException("MANUAL 模式下 masterUrl 不能为空");
        }
        ConfigBuilder builder = new ConfigBuilder()
                .withMasterUrl(cluster.getMasterUrl())
                .withNamespace(namespace)
                .withTrustCerts(Boolean.TRUE.equals(cluster.getTrustCerts()));
        if (StringUtils.hasText(cluster.getToken())) {
            builder.withOauthToken(cluster.getToken());
        }
        return new KubernetesClientBuilder().withConfig(builder.build()).build();
    }

    private void closeQuietly(KubernetesClient client) {
        if (client != null) {
            try {
                client.close();
            } catch (Exception e) {
                log.warn("[K8s] 关闭 KubernetesClient 时发生异常（可忽略）: {}", e.getMessage());
            }
        }
    }

    /**
     * 功能说明：连接失败时输出完整异常链，便于区分 TLS / 401 / 超时等（不记录证书或 Token）
     *
     * @param phase 失败阶段描述
     * @param e     捕获的异常
     */
    public static void logConnectFailure(String phase, Throwable e) {
        log.warn("[K8s] {} — {}", phase, formatConnectFailureDiagnostics(e));
        log.debug("[K8s] {} 完整堆栈", phase, e);
    }

    /**
     * 功能说明：格式化异常链与简短 TLS 提示，供日志或 API 错误摘要使用
     *
     * @param e 异常（可为 null）
     * @return 单行的异常链摘要，必要时附带 TLS 排查提示
     */
    public static String formatConnectFailureDiagnostics(Throwable e) {
        if (e == null) {
            return "(null)";
        }
        StringBuilder sb = new StringBuilder();
        Throwable t = e;
        int n = 0;
        final int maxDepth = 12;
        while (t != null && n < maxDepth) {
            if (n > 0) {
                sb.append(" <- ");
            }
            String msg = t.getMessage();
            if (msg == null) {
                msg = "(无消息)";
            } else {
                msg = msg.replace('\r', ' ').replace('\n', ' ');
                if (msg.length() > 600) {
                    msg = msg.substring(0, 597) + "...";
                }
            }
            sb.append(t.getClass().getSimpleName()).append(": ").append(msg);
            t = t.getCause();
            n++;
        }
        if (t != null) {
            sb.append(" <- ...(更多 cause 已省略)");
        }
        String hint = tlsFailureHint(e);
        if (hint != null) {
            sb.append(" | 提示: ").append(hint);
        }
        return sb.toString();
    }

    private static String tlsFailureHint(Throwable e) {
        Throwable t = e;
        while (t != null) {
            String cn = t.getClass().getName();
            String m = t.getMessage();
            if (cn.contains("SSL") || cn.contains("CertPath") || cn.contains("Certificate")) {
                return "TLS/证书校验失败：请确认 kubeconfig 中 server 地址与 apiserver 证书 SAN 一致（远程访问常需在 K3s 增加 tls-san），或临时用手动连接并勾选信任证书";
            }
            if (m != null) {
                String u = m.toLowerCase();
                if (u.contains("certificate") || u.contains("hostname") || u.contains("ssl")
                        || u.contains("trust anchor") || u.contains("handshake")) {
                    return "疑似 TLS/证书或主机名校验问题，见上文异常链中的 PKIX/Certificate 相关信息";
                }
            }
            t = t.getCause();
        }
        return null;
    }
}
