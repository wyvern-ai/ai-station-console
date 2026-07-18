package com.wyvern.station.adapter.websocket;

import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import com.wyvern.station.infrastructure.k8s.event.ActiveClusterChangedEvent;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.LogWatch;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import jakarta.websocket.server.ServerEndpointConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * 功能说明：实时日志 WebSocket 端点
 * <p>客户端通过 ws://host/ws/logs/{namespace}/{podName} 连接，服务端实时推送 Pod 日志流</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Component
@ServerEndpoint(value = "/ws/logs/{namespace}/{podName}",
        configurator = LogWebSocketEndpoint.HeaderConfigurator.class)
public class LogWebSocketEndpoint {

    /**
     * Spring 注入的 K8s 客户端持有器（@ServerEndpoint 不走 Spring DI，使用静态持有）
     */
    private static K8sClientHolder k8sClientHolder;

    /**
     * 鉴权开关（静态持有，与 HTTP 拦截器保持一致）
     */
    private static boolean authEnabled = false;

    /**
     * 鉴权关闭时使用的默认用户 ID
     */
    private static String devUserId = "dev-user";

    /**
     * RFC 1123 单段 DNS Label 正则（静态预编译，避免在循环内重复 compile）
     */
    private static final Pattern DNS_LABEL_SEGMENT =
            Pattern.compile("^[a-z0-9]([a-z0-9-]*[a-z0-9])?$");

    /**
     * 线程序号计数器，确保线程 dump 时每个工作线程名称唯一
     */
    private static final AtomicInteger THREAD_COUNTER = new AtomicInteger(0);

    /**
     * WebSocket 会话 -> LogWatch 映射，用于连接断开时清理资源
     */
    private static final ConcurrentHashMap<String, LogWatch> watchMap = new ConcurrentHashMap<>();

    /**
     * sessionId -&gt; Session 注册表，用于活跃集群切换时批量关闭在途 Pod Log 会话
     */
    private static final ConcurrentHashMap<String, Session> sessionMap = new ConcurrentHashMap<>();

    /**
     * 日志推送有界线程池（最大 50 并发连接，超出排队等待），使用 daemon 线程。
     * 保持 static 是因为 @ServerEndpoint 每次连接都会创建新实例；
     * 生命周期由 {@link com.wyvern.station.infrastructure.config.WebSocketConfig#destroyExecutor()}
     * 通过 @PreDestroy 统一管理。
     */
    private static final ExecutorService executor = new ThreadPoolExecutor(
            10, 50, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(200),
            r -> {
                Thread t = new Thread(r, "log-ws-" + THREAD_COUNTER.incrementAndGet());
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    /**
     * 功能说明：优雅关闭日志推送线程池
     * <p>由 Spring Bean {@link com.wyvern.station.infrastructure.config.WebSocketConfig}
     * 在容器关闭时（{@code @PreDestroy}）调用</p>
     */
    public static void shutdownExecutor() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5L, TimeUnit.SECONDS)) {
                executor.shutdownNow();
                log.warn("[LogWS] 线程池未在超时内优雅关闭，已强制终止");
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @Autowired
    public void setK8sClientHolder(K8sClientHolder holder) {
        LogWebSocketEndpoint.k8sClientHolder = holder;
    }

    @Autowired
    public void setSecurityConfig(
            @Value("${security.auth-enabled:false}") boolean authEnabledVal,
            @Value("${security.dev-user-id:dev-user}") String devUserIdVal) {
        LogWebSocketEndpoint.authEnabled = authEnabledVal;
        LogWebSocketEndpoint.devUserId = devUserIdVal;
    }

    /**
     * 功能说明：WebSocket 连接建立时，鉴权后开始推送指定 Pod 的实时日志
     *
     * <p>鉴权规则（与 HTTP 拦截器保持一致）：
     * <ul>
     *   <li>{@code auth-enabled=false}：无需鉴权，使用内置 dev-user 身份（本地开发）</li>
     *   <li>{@code auth-enabled=true}：从 HTTP Upgrade 握手的 {@code X-User-Id} 请求头中提取用户 ID，
     *       该头由上游网关在鉴权通过后注入，客户端不可伪造</li>
     * </ul>
     * </p>
     *
     * @param session   WebSocket 会话
     * @param namespace K8s 命名空间
     * @param podName   Pod 名称
     */
    @OnOpen
    public void onOpen(Session session,
                       @PathParam("namespace") String namespace,
                       @PathParam("podName") String podName) {
        String resolvedUserId = resolveUserId(session);
        if (resolvedUserId == null) {
            log.warn("[LogWS] 未授权的连接请求，缺少 X-User-Id 头: sessionId={}", session.getId());
            sendCloseMessage(session, "未授权：缺少用户身份信息，请确认网关配置");
            return;
        }
        // 输入格式校验：防止路径注入，namespace 和 podName 须符合 RFC 1123 DNS Label 规范
        if (!isValidDnsLabel(namespace) || !isValidDnsLabel(podName)) {
            log.warn("[LogWS] 非法的 namespace 或 podName 格式: namespace={}, pod={}, sessionId={}",
                    namespace, podName, session.getId());
            sendCloseMessage(session, "命名空间或 Pod 名称格式不合法");
            return;
        }
        log.info("[LogWS] 连接建立: namespace={}, pod={}, userId={}, sessionId={}",
                namespace, podName, resolvedUserId, session.getId());
        executor.submit(() -> streamLogs(session, namespace, podName));
    }

    /**
     * 功能说明：校验字符串是否符合 RFC 1123 DNS Label 规范
     * <p>规则：小写字母、数字、连字符（{@code -}）；不得以连字符开头或结尾；长度 1-63。
     * K8s namespace 和 Pod 名称均须符合此规范（Pod 名可含多段，但每段均合法）。</p>
     *
     * @param value 待校验字符串
     * @return true 合法；false 不合法
     */
    private static boolean isValidDnsLabel(String value) {
        if (value == null || value.isEmpty() || value.length() > 253) {
            return false;
        }
        // 允许点分多段（Pod 名如 my-pod.suffix），每段须符合 RFC 1123 label 规范
        for (String segment : value.split("\\.", -1)) {
            if (segment.isEmpty() || segment.length() > 63) {
                return false;
            }
            if (!DNS_LABEL_SEGMENT.matcher(segment).matches()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 功能说明：从 WebSocket 会话中解析用户 ID
     *
     * <p>鉴权关闭时直接返回内置 devUserId；开启时只从网关透传的 HTTP Upgrade 请求头
     * {@code X-User-Id} 中读取，与 HTTP 拦截器保持一致，不接受查询参数（防止伪造）。</p>
     *
     * @param session WebSocket 会话
     * @return 用户 ID；鉴权开启且未携带头信息时返回 {@code null}
     */
    private String resolveUserId(Session session) {
        if (!authEnabled) {
            return devUserId;
        }
        // 仅从握手阶段由 HeaderConfigurator 注入的请求头中读取（网关透传，不可伪造）
        Object headerUserId = session.getUserProperties().get("X-User-Id");
        if (headerUserId instanceof String s && StringUtils.hasText(s)) {
            return s;
        }
        return null;
    }

    /**
     * 功能说明：WebSocket 握手阶段提取 HTTP 请求头
     * <p>由于 JSR-356 的 {@code @ServerEndpoint} 不支持直接访问 HTTP 请求头，
     * 通过此 Configurator 在握手时将 {@code X-User-Id} 等头信息注入 {@code userProperties}，
     * 后续可在 {@code Session} 中读取。</p>
     */
    public static class HeaderConfigurator extends ServerEndpointConfig.Configurator {
        @Override
        public void modifyHandshake(ServerEndpointConfig config,
                                    HandshakeRequest request,
                                    HandshakeResponse response) {
            List<String> userIdHeader = request.getHeaders().get("X-User-Id");
            if (userIdHeader != null && !userIdHeader.isEmpty()) {
                config.getUserProperties().put("X-User-Id", userIdHeader.get(0));
            }
        }
    }

    /**
     * 功能说明：WebSocket 连接关闭时，清理 LogWatch 资源
     *
     * @param session WebSocket 会话
     */
    @OnClose
    public void onClose(Session session) {
        String sessionId = session.getId();
        sessionMap.remove(sessionId);
        LogWatch watch = watchMap.remove(sessionId);
        if (watch != null) {
            try {
                watch.close();
            } catch (Exception e) {
                log.debug("[LogWS] 关闭 LogWatch 异常: {}", e.getMessage());
            }
        }
        log.info("[LogWS] 连接关闭: sessionId={}", sessionId);
    }

    /**
     * 功能说明：监听活跃集群切换事件，强制关闭所有在途 Pod Log 会话
     *
     * <p>切换集群后旧集群的日志流不再有意义，统一关闭，前端感知后可重新订阅。</p>
     *
     * @param event 活跃集群切换事件
     */
    @EventListener
    public void onActiveClusterChanged(ActiveClusterChangedEvent event) {
        if (sessionMap.isEmpty()) {
            return;
        }
        log.info("[LogWS] 活跃集群已切换 ({} -> {})，关闭 {} 个在途 Pod Log 会话",
                event.getOldClusterId(), event.getNewClusterId(), sessionMap.size());
        for (String sessionId : sessionMap.keySet().toArray(new String[0])) {
            Session s = sessionMap.get(sessionId);
            if (s == null) continue;
            sendCloseMessage(s, "集群已切换，日志流已断开，请重新打开");
        }
    }

    /**
     * 功能说明：WebSocket 异常处理
     *
     * @param session   WebSocket 会话
     * @param throwable 异常
     */
    @OnError
    public void onError(Session session, Throwable throwable) {
        log.error("[LogWS] 连接异常: sessionId={}", session.getId(), throwable);
        onClose(session);
    }

    private void streamLogs(Session session, String namespace, String podName) {
        String sessionId = session.getId();
        KubernetesClient client = k8sClientHolder != null ? k8sClientHolder.getClientIfPresent() : null;
        if (client == null) {
            log.warn("[LogWS] K3s 未连接，拒绝日志流: sessionId={}", sessionId);
            sendCloseMessage(session, "K3s 未连接，请在系统设置中配置并连接集群后再试");
            return;
        }
        try {
            String container = getQueryParam(session, "container");
            var podOp = client.pods().inNamespace(namespace).withName(podName);
            LogWatch watch = (container != null && !container.isBlank())
                    ? podOp.inContainer(container).tailingLines(200).watchLog()
                    : podOp.tailingLines(200).watchLog();

            watchMap.put(sessionId, watch);
            sessionMap.put(sessionId, session);

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(watch.getOutput(), StandardCharsets.UTF_8))) {
                String line;
                // 使用 getBasicRemote()（同步发送），日志读取速率自然受限于客户端接收速率，
                // 避免异步队列无限累积导致服务端内存压力。
                while (session.isOpen() && (line = reader.readLine()) != null) {
                    session.getBasicRemote().sendText(line);
                }
            }
        } catch (IOException e) {
            log.warn("[LogWS] 日志流读取结束: {}/{}, sessionId={}", namespace, podName, sessionId);
            sendCloseMessage(session, "日志流已结束");
        } catch (Exception e) {
            log.error("[LogWS] 日志流异常: {}/{}, sessionId={}", namespace, podName, sessionId, e);
            sendCloseMessage(session, "服务端异常，日志流已中断，请稍后重试");
        }
    }

    private String getQueryParam(Session session, String key) {
        Map<String, List<String>> params = session.getRequestParameterMap();
        List<String> values = params != null ? params.get(key) : null;
        return (values != null && !values.isEmpty()) ? values.get(0) : null;
    }

    private void sendCloseMessage(Session session, String message) {
        if (session.isOpen()) {
            try {
                session.getAsyncRemote().sendText("[SYSTEM] " + message);
                session.close();
            } catch (IOException e) {
                log.debug("[LogWS] 发送关闭消息失败: {}", e.getMessage());
            }
        }
    }
}
