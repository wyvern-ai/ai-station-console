package com.wyvern.station.adapter.websocket;

import com.wyvern.station.app.service.SshCredentialService;
import com.wyvern.station.infrastructure.dao.entity.SshCredentialEntity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcraft.jsch.ChannelShell;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.ServerEndpoint;
import jakarta.websocket.server.ServerEndpointConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 功能说明：SSH 主机终端 WebSocket 端点
 * <p>支持两种连接模式：
 * <ul>
 *   <li><b>凭据模式</b>：ws://host/ws/ssh?credentialId=123 — 服务端从数据库读取凭据自动连接</li>
 *   <li><b>手动模式</b>：ws://host/ws/ssh — 首帧必须以 {@code CONNECT:} 开头，后跟 JSON 连接参数：
 *       {@code {"host":"...","port":22,"username":"...","authType":"PASSWORD","secret":"..."}}</li>
 * </ul>
 * 协议约定（连接建立后）：
 * <ul>
 *   <li>普通输入：直接写入 SSH shell stdin</li>
 *   <li>Resize：{@code RESIZE:{cols}:{rows}}</li>
 * </ul>
 * </p>
 *
 * @author wyvern
 * @since 2026-04-16
 * @version 1.0
 */
@Slf4j
@Component
@ServerEndpoint(value = "/ws/ssh",
        configurator = SshWebSocketEndpoint.HeaderConfigurator.class)
public class SshWebSocketEndpoint {

    private static SshCredentialService sshCredentialService;
    private static ObjectMapper objectMapper;
    private static boolean authEnabled = false;
    private static String devUserId = "dev-user";

    private static final String RESIZE_PREFIX = "RESIZE:";
    private static final String CONNECT_PREFIX = "CONNECT:";

    /**
     * WebSocket sessionId → SshSession（含 JSch Session + ChannelShell）。
     * 每个 WS 连接对应一条 SSH 会话，由 @OnClose / pumpOutput 清理。
     */
    private static final ConcurrentHashMap<String, SshSession> sessionMap = new ConcurrentHashMap<>();

    /**
     * SSH 输出泵线程池：等价于有上限的 newCachedThreadPool。
     * <p>使用 {@link SynchronousQueue}（容量为零）确保每个任务立即分配线程，
     * 而不会像有容量的队列那样把任务缓存起来等待核心线程空闲。
     * SSH 泵任务永不退出（阻塞 read 直到会话关闭），若使用有容量队列，
     * 核心线程全忙时第 11–20 个连接的泵会进入队列等待，导致终端无响应。</p>
     * 上限 500 个并发 SSH 连接；超出时拒绝并记录告警。
     */
    private static final ExecutorService OUTPUT_PUMP_EXECUTOR =
            new ThreadPoolExecutor(
                    0, 500,
                    60L, TimeUnit.SECONDS,
                    new SynchronousQueue<>(),
                    r -> {
                        Thread t = new Thread(r);
                        t.setName("ssh-output-pump-" + t.getId());
                        t.setDaemon(true);
                        return t;
                    },
                    (r, executor) -> {
                        // 必须抛异常而不是静默丢弃：否则 submit 会返回一个永不运行的 Future，
                        // 前端收到 CONNECTED 后终端却收不到任何输出（假死），且 SSH 会话/TCP 连接泄漏。
                        // 抛 RejectedExecutionException 后由 connectSsh 的 catch 统一清理 JSch 资源。
                        log.warn("[SshWS] 输出泵线程池已满（上限 500），拒绝新连接（当前活跃: {}）",
                                executor.getActiveCount());
                        throw new RejectedExecutionException("SSH 服务并发已达上限（500），请稍后重试");
                    }
            );

    @Autowired
    public void setSshCredentialService(SshCredentialService service) {
        SshWebSocketEndpoint.sshCredentialService = service;
    }

    @Autowired
    public void setObjectMapper(ObjectMapper mapper) {
        SshWebSocketEndpoint.objectMapper = mapper;
    }

    @Autowired
    public void setSecurityConfig(
            @Value("${security.auth-enabled:false}") boolean authEnabledVal,
            @Value("${security.dev-user-id:dev-user}") String devUserIdVal) {
        SshWebSocketEndpoint.authEnabled = authEnabledVal;
        SshWebSocketEndpoint.devUserId = devUserIdVal;
    }

    // ──────────────────────────────────────────────────────────────────────────

    @OnOpen
    public void onOpen(Session session) {
        String userId = resolveUserId(session);
        if (userId == null) {
            sendCloseMessage(session, "未授权：缺少用户身份信息");
            return;
        }
        session.setMaxTextMessageBufferSize(64 * 1024);

        String credentialIdStr = getQueryParam(session, "credentialId");
        if (StringUtils.hasText(credentialIdStr)) {
            // 凭据模式：立即连接（含 PRIVATE/SHARED 权限校验）
            try {
                long credentialId = Long.parseLong(credentialIdStr);
                SshCredentialEntity cred = sshCredentialService.loadEntityWithAccess(credentialId, userId);
                connectSsh(session, cred.getHost(), cred.getPort() != null ? cred.getPort() : 22,
                        cred.getUsername(), cred.getAuthType(), cred.getSecret(), cred.getPassphrase());
            } catch (NumberFormatException e) {
                sendCloseMessage(session, "参数错误：credentialId 必须为数字");
            } catch (Exception e) {
                log.error("[SshWS] 凭据连接失败: credentialId={}, sessionId={}", credentialIdStr, session.getId(), e);
                sendCloseMessage(session, "SSH 连接失败：" + e.getMessage());
            }
        }
        // 手动模式：等待首帧 CONNECT: 消息，此处不做任何操作
    }

    @OnMessage
    public void onMessage(Session session, String message) {
        String sessionId = session.getId();

        if (message.startsWith(CONNECT_PREFIX)) {
            handleConnect(session, message.substring(CONNECT_PREFIX.length()));
            return;
        }

        if (message.startsWith(RESIZE_PREFIX)) {
            handleResize(sessionId, message);
            return;
        }

        SshSession sshSession = sessionMap.get(sessionId);
        if (sshSession == null || sshSession.stdin == null) {
            return;
        }
        try {
            sshSession.stdin.write(message.getBytes(StandardCharsets.UTF_8));
            sshSession.stdin.flush();
        } catch (IOException e) {
            log.debug("[SshWS] stdin 写入失败（会话可能已关闭）: sessionId={}", sessionId);
        }
    }

    @OnClose
    public void onClose(Session session) {
        closeResources(session.getId());
        log.info("[SshWS] 连接关闭: sessionId={}", session.getId());
    }

    @OnError
    public void onError(Session session, Throwable throwable) {
        // 容器在 @OnError 之后会自动触发 @OnClose，无需手动调用，避免 closeResources 重复执行
        log.error("[SshWS] 连接异常: sessionId={}", session.getId(), throwable);
    }

    // ──────────────────────────────────────────────────────────────────────────

    private void handleConnect(Session session, String json) {
        if (sessionMap.containsKey(session.getId())) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            String host = node.path("host").asText();
            int port = node.path("port").asInt(22);
            String username = node.path("username").asText();
            String authType = node.path("authType").asText("PASSWORD");
            String secret = node.path("secret").asText(null);
            String passphrase = node.path("passphrase").asText(null);

            if (!StringUtils.hasText(host) || !StringUtils.hasText(username)) {
                sendCloseMessage(session, "参数错误：host 和 username 不能为空");
                return;
            }
            if (port < 1 || port > 65535) {
                sendCloseMessage(session, "参数错误：port 必须在 1–65535 范围内");
                return;
            }
            log.info("[SshWS] 尝试建立 SSH 连接: {}@{}:{}, sessionId={}", username, host, port, session.getId());
            connectSsh(session, host, port, username, authType, secret, passphrase);
        } catch (Exception e) {
            log.error("[SshWS] 手动连接失败: sessionId={}, cause={}", session.getId(), e.getMessage(), e);
            sendCloseMessage(session, buildConnectErrorMessage(e));
        }
    }

    /**
     * 将 JSch/网络层异常翻译成前端可读的提示。
     * 对常见的 socket 超时 / 连接拒绝 / 未知主机 / 认证失败分别给出可操作的排查指引。
     *
     * @param e 捕获到的异常
     * @return 面向终端用户的错误消息
     */
    private String buildConnectErrorMessage(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String msg = e.getMessage() == null ? "" : e.getMessage();
        if (root instanceof java.net.SocketTimeoutException
                || msg.contains("socket is not established") || msg.contains("Connect timed out")) {
            return "连接超时：TCP 无法建立。请排查 host/port 是否正确、目标机 sshd 是否监听该端口、防火墙/安全组是否放行、网络是否可达。";
        }
        if (root instanceof java.net.ConnectException || msg.contains("Connection refused")) {
            return "连接被拒绝：目标端口未监听或 sshd 未启动。";
        }
        if (root instanceof java.net.UnknownHostException) {
            return "未知主机：" + root.getMessage() + "，请检查域名或 IP 是否正确。";
        }
        if (msg.contains("Auth fail") || msg.contains("USERAUTH fail") || msg.contains("Auth cancel")) {
            return "认证失败：用户名/密码/私钥不正确。";
        }
        return "SSH 连接失败：" + msg;
    }

    private void connectSsh(Session wsSession, String host, int port,
                            String username, String authType, String secret, String passphrase) throws JSchException, IOException {
        JSch jsch = new JSch();

        if ("PRIVATE_KEY".equalsIgnoreCase(authType) && StringUtils.hasText(secret)) {
            byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
            byte[] passphraseBytes = StringUtils.hasText(passphrase) ? passphrase.getBytes(StandardCharsets.UTF_8) : null;
            jsch.addIdentity("key-" + wsSession.getId(), keyBytes, null, passphraseBytes);
        }

        com.jcraft.jsch.Session sshSession = jsch.getSession(username, host, port);
        // 禁用严格主机校验：终端工具场景无 known_hosts 管理，权衡可用性与 MITM 风险，
        // 如需强制验证请改为 "yes" 并挂载 known_hosts 文件
        sshSession.setConfig("StrictHostKeyChecking", "no");
        sshSession.setConfig("PreferredAuthentications", "publickey,password,keyboard-interactive");
        if ("PASSWORD".equalsIgnoreCase(authType) && StringUtils.hasText(secret)) {
            sshSession.setPassword(secret);
        }
        sshSession.connect(15_000);

        // 从 sshSession.connect 成功到 holder 入 sessionMap 之间的全部代码必须用 try/catch 保护：
        // 任何 openChannel / getStreams / channel.connect 异常若未清理 sshSession，
        // 会导致已连接的 JSch session 与底层 TCP 连接永久泄漏（@OnClose 找不到 holder 无法清理）。
        ChannelShell channel = null;
        try {
            channel = (ChannelShell) sshSession.openChannel("shell");
            channel.setPtyType("xterm-256color");
            channel.setPtySize(220, 50, 0, 0);

            OutputStream stdin = channel.getOutputStream();
            InputStream stdout = channel.getInputStream();

            channel.connect(10_000);

            SshSession holder = new SshSession(sshSession, channel, stdin);
            sessionMap.put(wsSession.getId(), holder);
            log.info("[SshWS] SSH 连接成功: {}@{}:{}, sessionId={}", username, host, port, wsSession.getId());

            // 必须先发 CONNECTED 再启动泵：前端收到 CONNECTED 后才初始化 xterm.js 终端并设置 s.term，
            // 若泵先运行，首条 SSH 输出到达时 s.term 尚为 null，输出会被静默丢弃。
            sendText(wsSession, "[SYSTEM] CONNECTED:" + username + "@" + host);

            // 将 SSH 输出异步推送到 WebSocket（SynchronousQueue 确保每个连接立即分配线程）
            OUTPUT_PUMP_EXECUTOR.submit(() -> pumpOutput(wsSession, stdout));
        } catch (JSchException | IOException | RuntimeException ex) {
            // 失败时同步回收全部资源：
            // 1) 若已写入 sessionMap（例如 submit 失败时），先移除避免 onMessage 访问悬空 stdin
            // 2) disconnect channel + sshSession 关闭 TCP 连接
            sessionMap.remove(wsSession.getId());
            if (channel != null) {
                try { channel.disconnect(); } catch (Exception ignored) {}
            }
            try { sshSession.disconnect(); } catch (Exception ignored) {}
            throw ex;
        }
    }

    private void pumpOutput(Session wsSession, InputStream stdout) {
        // 使用增量 CharsetDecoder，正确处理 UTF-8 多字节字符跨 read() 块的情况
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE);
        byte[] readBuf = new byte[4096];
        ByteBuffer inBuf = ByteBuffer.allocate(8192);
        CharBuffer outBuf = CharBuffer.allocate(8192);
        // 断开原因，便于前端/排障区分是正常退出、IO 异常还是 WS 先关
        String reason = "eof";
        try {
            int len;
            while ((len = stdout.read(readBuf)) != -1) {
                if (!wsSession.isOpen()) {
                    reason = "ws_closed";
                    break;
                }
                inBuf.put(readBuf, 0, len);
                inBuf.flip();
                decoder.decode(inBuf, outBuf, false);
                inBuf.compact();   // 保留未完整解码的尾部字节，等待下次读取补齐
                outBuf.flip();
                if (outBuf.hasRemaining()) {
                    // 必须使用 BasicRemote（同步）而非 AsyncRemote：pumpOutput 循环
                    // 在单线程里连续写，若上次 async 发送未完成，Tomcat 会抛
                    // IllegalStateException: remote endpoint in state [TEXT_FULL_WRITING]，
                    // 导致 SSH 输出高频时（如 clear/ls/tail 大文件）连接被误判为断开。
                    // Basic 同步阻塞至帧写完，天然串行化，与专用线程模型契合。
                    wsSession.getBasicRemote().sendText(outBuf.toString());
                }
                outBuf.clear();
            }
        } catch (IOException e) {
            reason = "io_error";
            log.info("[SshWS] SSH 输出流异常结束: sessionId={}, cause={}", wsSession.getId(), e.getMessage());
        } catch (IllegalStateException e) {
            // WS 已被异步关闭后 sendText 抛出；属正常并发路径，非错误
            reason = "ws_closed";
            log.debug("[SshWS] WebSocket 已关闭，停止输出推送: sessionId={}", wsSession.getId());
        } finally {
            log.info("[SshWS] SSH 会话断开: sessionId={}, reason={}", wsSession.getId(), reason);
            closeResources(wsSession.getId());
            // 协议格式：[SYSTEM] DISCONNECTED:<reason>；sendCloseMessage 会统一加 "[SYSTEM] " 前缀
            sendCloseMessage(wsSession, "DISCONNECTED:" + reason);
        }
    }

    /**
     * 应用关闭时优雅终止输出泵线程池。
     * 等待 5 秒待现有任务自行结束，超时后强制中断。
     */
    @jakarta.annotation.PreDestroy
    public void shutdown() {
        OUTPUT_PUMP_EXECUTOR.shutdown();
        try {
            if (!OUTPUT_PUMP_EXECUTOR.awaitTermination(5, TimeUnit.SECONDS)) {
                OUTPUT_PUMP_EXECUTOR.shutdownNow();
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private void handleResize(String sessionId, String message) {
        try {
            String[] parts = message.substring(RESIZE_PREFIX.length()).split(":");
            if (parts.length != 2) {
                return;
            }
            int cols = Integer.parseInt(parts[0]);
            int rows = Integer.parseInt(parts[1]);
            // 防御性校验：异常 cols/rows 可能导致下游 PTY 行为异常，或被用作异常输入测试
            if (cols < 1 || cols > 1000 || rows < 1 || rows > 1000) {
                log.debug("[SshWS] Resize 参数越界，忽略: cols={}, rows={}, sessionId={}", cols, rows, sessionId);
                return;
            }
            SshSession holder = sessionMap.get(sessionId);
            if (holder != null && holder.channel != null) {
                holder.channel.setPtySize(cols, rows, 0, 0);
            }
        } catch (Exception e) {
            log.debug("[SshWS] Resize 解析失败: {}, sessionId={}", message, sessionId);
        }
    }

    private void closeResources(String sessionId) {
        SshSession holder = sessionMap.remove(sessionId);
        if (holder != null) {
            try { if (holder.channel != null) holder.channel.disconnect(); } catch (Exception ignored) {}
            try { if (holder.jschSession != null) holder.jschSession.disconnect(); } catch (Exception ignored) {}
        }
    }

    private void sendText(Session session, String text) {
        if (session.isOpen()) {
            try {
                // 统一使用 BasicRemote（同步）：与 pumpOutput 串行化，避免 Tomcat
                // 在上次 async 发送未完成时再次 sendText 抛 TEXT_FULL_WRITING
                session.getBasicRemote().sendText(text);
            } catch (IOException | IllegalStateException e) {
                log.debug("[SshWS] 发送消息失败: {}", e.getMessage());
            }
        }
    }

    private void sendCloseMessage(Session session, String message) {
        if (!session.isOpen()) {
            return;
        }
        // 使用 getBasicRemote() 同步发送，保证消息先落地再关闭连接；
        // 若用 getAsyncRemote() 后立即 close()，错误提示可能被丢弃，用户看不到失败原因
        try {
            session.getBasicRemote().sendText("[SYSTEM] " + message);
        } catch (IOException | IllegalStateException e) {
            log.debug("[SshWS] 发送关闭消息失败: {}", e.getMessage());
        }
        try {
            session.close();
        } catch (IOException e) {
            log.debug("[SshWS] 关闭会话失败: {}", e.getMessage());
        }
    }

    private String getQueryParam(Session session, String key) {
        Map<String, List<String>> params = session.getRequestParameterMap();
        List<String> values = params != null ? params.get(key) : null;
        return (values != null && !values.isEmpty()) ? values.get(0) : null;
    }

    private String resolveUserId(Session session) {
        if (!authEnabled) return devUserId;
        Object headerUserId = session.getUserProperties().get("X-User-Id");
        if (headerUserId instanceof String s && StringUtils.hasText(s)) return s;
        return null;
    }

    // ──────────────────────────────────────────────────────────────────────────

    /**
     * SSH 会话资源持有器。
     * 绑定 JSch Session、Shell 通道与 stdin 流，随 WebSocket 生命周期统一释放。
     */
    private record SshSession(
            com.jcraft.jsch.Session jschSession,
            ChannelShell channel,
            OutputStream stdin) {}

    /**
     * WebSocket 握手期间提取 HTTP 请求头并存入 userProperties，
     * 供 onOpen 读取 X-User-Id 做身份识别。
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
