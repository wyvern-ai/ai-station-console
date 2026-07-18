package com.wyvern.station.adapter.websocket;

import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import com.wyvern.station.infrastructure.k8s.event.ActiveClusterChangedEvent;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.ContainerResource;
import io.fabric8.kubernetes.client.dsl.ExecListener;
import io.fabric8.kubernetes.client.dsl.ExecWatch;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 功能说明：容器交互终端 WebSocket 端点
 * <p>客户端通过 ws://host/ws/exec/{namespace}/{podName} 连接，
 * 服务端通过 kubectl exec 与容器 Shell 双向透传，支持 xterm.js。
 * 协议约定：
 * <ul>
 *   <li>输入消息（文本帧）：直接写入 stdin（xterm 发送的按键字符串，含控制序列）</li>
 *   <li>输出消息（文本帧）：stdout 原始字节转 UTF-8 推送给客户端（TTY 模式下 stderr 已由内核 PTY 合并至 stdout）</li>
 *   <li>Resize 消息（文本帧）：以 {@code RESIZE:{cols}:{rows}} 格式传入，后端通过
 *       {@link ExecWatch#resize(int, int)} 通知内核更新 PTY 大小</li>
 * </ul>
 * </p>
 *
 * @author wyvern
 * @since 2026-04-16
 * @version 1.0
 */
@Slf4j
@Component
@ServerEndpoint(value = "/ws/exec/{namespace}/{podName}",
        configurator = ExecWebSocketEndpoint.HeaderConfigurator.class)
public class ExecWebSocketEndpoint {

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
     * RFC 1123 单段 DNS Label 正则（与 LogWebSocketEndpoint 保持一致）
     */
    private static final Pattern DNS_LABEL_SEGMENT =
            Pattern.compile("^[a-z0-9]([a-z0-9-]*[a-z0-9])?$");

    /**
     * Resize 消息前缀
     */
    private static final String RESIZE_PREFIX = "RESIZE:";

    /**
     * WebSocket 会话 -> ExecWatch 映射，用于连接断开时清理资源
     */
    private static final ConcurrentHashMap<String, ExecWatch> watchMap = new ConcurrentHashMap<>();

    /**
     * sessionId -&gt; Session 注册表，用于活跃集群切换时批量关闭在途 Pod Exec 会话
     */
    private static final ConcurrentHashMap<String, Session> sessionMap = new ConcurrentHashMap<>();


    @Autowired
    public void setK8sClientHolder(K8sClientHolder holder) {
        ExecWebSocketEndpoint.k8sClientHolder = holder;
    }

    @Autowired
    public void setSecurityConfig(
            @Value("${security.auth-enabled:false}") boolean authEnabledVal,
            @Value("${security.dev-user-id:dev-user}") String devUserIdVal) {
        ExecWebSocketEndpoint.authEnabled = authEnabledVal;
        ExecWebSocketEndpoint.devUserId = devUserIdVal;
    }

    /**
     * 功能说明：WebSocket 连接建立时，启动容器 Shell 会话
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
            log.warn("[ExecWS] 未授权的连接请求: sessionId={}", session.getId());
            sendCloseMessage(session, "未授权：缺少用户身份信息，请确认网关配置");
            return;
        }
        if (!isValidDnsLabel(namespace) || !isValidDnsLabel(podName)) {
            log.warn("[ExecWS] 非法的 namespace 或 podName: namespace={}, pod={}, sessionId={}",
                    namespace, podName, session.getId());
            sendCloseMessage(session, "命名空间或 Pod 名称格式不合法");
            return;
        }

        KubernetesClient client = k8sClientHolder != null ? k8sClientHolder.getClientIfPresent() : null;
        if (client == null) {
            log.warn("[ExecWS] K3s 未连接，拒绝 exec: sessionId={}", session.getId());
            sendCloseMessage(session, "K3s 未连接，请在系统设置中配置并连接集群后再试");
            return;
        }

        String container = getQueryParam(session, "container");
        log.info("[ExecWS] 连接建立: namespace={}, pod={}, container={}, userId={}, sessionId={}",
                namespace, podName, container, resolvedUserId, session.getId());

        try {
            session.setMaxTextMessageBufferSize(64 * 1024);
            String sessionId = session.getId();

            ExecWatch watch = buildExecWatch(client, namespace, podName, container, session, sessionId);
            watchMap.put(sessionId, watch);
            sessionMap.put(sessionId, session);
        } catch (Exception e) {
            log.error("[ExecWS] exec 启动失败: {}/{}, sessionId={}", namespace, podName, session.getId(), e);
            sendCloseMessage(session, "容器 Shell 启动失败：" + e.getMessage());
        }
    }

    /**
     * 功能说明：接收客户端（xterm.js）发来的输入并写入容器 stdin；
     * 若消息以 {@code RESIZE:} 开头则解析并调整 PTY 窗口大小
     *
     * @param session WebSocket 会话
     * @param message 输入字符串（键盘按键或 Resize 指令）
     */
    @OnMessage
    public void onMessage(Session session, String message) {
        String sessionId = session.getId();
        if (message.startsWith(RESIZE_PREFIX)) {
            handleResize(sessionId, message);
            return;
        }
        ExecWatch watch = watchMap.get(sessionId);
        if (watch == null) {
            return;
        }
        try {
            OutputStream stdin = watch.getInput();
            stdin.write(message.getBytes(StandardCharsets.UTF_8));
            stdin.flush();
        } catch (IOException e) {
            log.debug("[ExecWS] stdin 写入失败（会话可能已关闭）: sessionId={}", sessionId);
        }
    }

    /**
     * 功能说明：WebSocket 连接关闭时，清理 ExecWatch 和 stdin 资源
     *
     * @param session WebSocket 会话
     */
    @OnClose
    public void onClose(Session session) {
        String sessionId = session.getId();
        closeResources(sessionId);
        log.info("[ExecWS] 连接关闭: sessionId={}", sessionId);
    }

    /**
     * 功能说明：WebSocket 异常处理
     *
     * @param session   WebSocket 会话
     * @param throwable 异常
     */
    @OnError
    public void onError(Session session, Throwable throwable) {
        log.error("[ExecWS] 连接异常: sessionId={}", session.getId(), throwable);
        onClose(session);
    }

    // ──────────────────────────────────────────────────────────────────────────

    private ExecWatch buildExecWatch(KubernetesClient client,
                                     String namespace, String podName, String container,
                                     Session session, String sessionId) {
        // ContainerResource 接口上定义了 redirectingInput()，必须先调用，才能通过 ExecWatch#getInput() 写入 stdin
        ContainerResource containerRes = (container != null && !container.isBlank())
                ? client.pods().inNamespace(namespace).withName(podName).inContainer(container)
                : client.pods().inNamespace(namespace).withName(podName);

        WebSocketOutputStream wsOut = new WebSocketOutputStream(session, sessionId);

        // withTTY() 后内核 PTY 已将 stderr 合并至 stdout，不再单独挂 writingError 防止重复输出
        return containerRes
                .redirectingInput()
                .writingOutput(wsOut)
                .withTTY()
                .usingListener(new ExecListener() {
                    @Override
                    public void onOpen() {
                        log.debug("[ExecWS] exec onOpen: sessionId={}", sessionId);
                        sendText(session, "\r\n[已连接到容器 Shell]\r\n");
                    }

                    @Override
                    public void onFailure(Throwable t, Response response) {
                        log.warn("[ExecWS] exec failure: sessionId={}, msg={}", sessionId,
                                t != null ? t.getMessage() : "unknown");
                        sendCloseMessage(session, "容器 Shell 连接失败：" +
                                (t != null ? t.getMessage() : "未知错误"));
                    }

                    @Override
                    public void onClose(int code, String reason) {
                        log.info("[ExecWS] exec onClose: sessionId={}, code={}, reason={}",
                                sessionId, code, reason);
                        // 主动从 map 中移除，避免后续 @OnClose 再次 close() 产生异常日志
                        watchMap.remove(sessionId);
                        sendCloseMessage(session, "\r\n[Shell 已退出]");
                    }
                })
                .exec("/bin/sh", "-c",
                        "TERM=xterm-256color; export TERM; "
                                + "([ -f /bin/bash ] && exec /bin/bash) "
                                + "|| ([ -f /bin/sh ] && exec /bin/sh)");
    }

    private void handleResize(String sessionId, String message) {
        try {
            // 格式：RESIZE:{cols}:{rows}
            String[] parts = message.substring(RESIZE_PREFIX.length()).split(":");
            if (parts.length == 2) {
                int cols = Integer.parseInt(parts[0]);
                int rows = Integer.parseInt(parts[1]);
                ExecWatch watch = watchMap.get(sessionId);
                if (watch != null) {
                    watch.resize(cols, rows);
                }
            }
        } catch (Exception e) {
            log.debug("[ExecWS] Resize 消息解析失败: {}, sessionId={}", message, sessionId);
        }
    }

    private void closeResources(String sessionId) {
        ExecWatch watch = watchMap.remove(sessionId);
        sessionMap.remove(sessionId);
        if (watch != null) {
            try { watch.close(); } catch (Exception e) {
                log.debug("[ExecWS] 关闭 ExecWatch 异常: {}", e.getMessage());
            }
        }
    }

    /**
     * 功能说明：监听活跃集群切换事件，强制关闭所有在途 Pod Exec 会话
     *
     * <p>切换集群后，继续挂在旧集群 Pod 上的终端/日志流会造成跨集群串流，
     * 故在此统一中断；前端会感知到 WebSocket 关闭，提示用户重新打开终端。</p>
     *
     * @param event 活跃集群切换事件
     */
    @EventListener
    public void onActiveClusterChanged(ActiveClusterChangedEvent event) {
        if (sessionMap.isEmpty()) {
            return;
        }
        log.info("[ExecWS] 活跃集群已切换 ({} -> {})，关闭 {} 个在途 Pod Exec 会话",
                event.getOldClusterId(), event.getNewClusterId(), sessionMap.size());
        // 复制 keySet 防止迭代中 remove 引发 ConcurrentModificationException
        for (String sessionId : sessionMap.keySet().toArray(new String[0])) {
            Session s = sessionMap.get(sessionId);
            if (s == null) continue;
            sendCloseMessage(s, "\r\n[集群已切换，Pod 终端已断开，请重新打开]\r\n");
            closeResources(sessionId);
        }
    }

    private void sendText(Session session, String text) {
        if (session.isOpen()) {
            try {
                session.getAsyncRemote().sendText(text);
            } catch (Exception e) {
                log.debug("[ExecWS] 发送消息失败: {}", e.getMessage());
            }
        }
    }

    private void sendCloseMessage(Session session, String message) {
        if (session.isOpen()) {
            try {
                session.getAsyncRemote().sendText("[SYSTEM] " + message);
                session.close();
            } catch (IOException e) {
                log.debug("[ExecWS] 发送关闭消息失败: {}", e.getMessage());
            }
        }
    }

    private String getQueryParam(Session session, String key) {
        Map<String, List<String>> params = session.getRequestParameterMap();
        List<String> values = params != null ? params.get(key) : null;
        return (values != null && !values.isEmpty()) ? values.get(0) : null;
    }

    private String resolveUserId(Session session) {
        if (!authEnabled) {
            return devUserId;
        }
        Object headerUserId = session.getUserProperties().get("X-User-Id");
        if (headerUserId instanceof String s && StringUtils.hasText(s)) {
            return s;
        }
        return null;
    }

    private static boolean isValidDnsLabel(String value) {
        if (value == null || value.isEmpty() || value.length() > 253) {
            return false;
        }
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
     * 功能说明：将容器 stdout 输出实时推送到 WebSocket 客户端（xterm.js）
     * <p>TTY 模式下 stderr 已由内核 PTY 合并至 stdout，仅需处理 stdout 流。</p>
     */
    private static class WebSocketOutputStream extends OutputStream {

        private final Session session;
        private final String sessionId;

        WebSocketOutputStream(Session session, String sessionId) {
            this.session = session;
            this.sessionId = sessionId;
        }

        @Override
        public void write(int b) throws IOException {
            // 避免共享字节数组的并发风险，直接构造单字节数组作为局部变量
            write(new byte[]{(byte) b}, 0, 1);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            if (!session.isOpen() || len <= 0) {
                return;
            }
            try {
                String text = new String(b, off, len, StandardCharsets.UTF_8);
                session.getAsyncRemote().sendText(text);
            } catch (Exception e) {
                log.debug("[ExecWS] 推送输出失败: sessionId={}", sessionId);
            }
        }
    }

    /**
     * 功能说明：WebSocket 握手阶段提取 HTTP 请求头，注入 userProperties（与 LogWebSocketEndpoint 一致）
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
}
