package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.response.WorkloadResponse;
import com.wyvern.station.app.service.WorkloadService;
import com.wyvern.station.infrastructure.k8s.K8sClientFacade;
import io.fabric8.kubernetes.client.dsl.LogWatch;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 功能说明：集群工作负载服务实现
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkloadServiceImpl implements WorkloadService {

    private final K8sClientFacade k8sClientFacade;

    @Qualifier("logStreamExecutor")
    private final Executor logStreamExecutor;

    @Override
    public List<WorkloadResponse> listWorkloads(String namespace) {
        return k8sClientFacade.listWorkloads(namespace);
    }

    @Override
    public List<Map<String, Object>> listPodsForWorkload(String namespace, String kind, String workloadName) {
        return k8sClientFacade.listPodsForWorkload(namespace, kind, workloadName);
    }

    @Override
    public String getPodLogs(String namespace, String podName, String containerName, int tailLines) {
        return k8sClientFacade.getPodLogs(namespace, podName, containerName, tailLines);
    }

    @Override
    public SseEmitter streamPodLogs(String namespace, String podName, String containerName, int tailLines) {
        SseEmitter emitter = new SseEmitter(0L); // 0 = 不超时，由客户端主动断连
        AtomicReference<LogWatch> logWatchRef = new AtomicReference<>();

        Runnable cleanup = () -> {
            LogWatch lw = logWatchRef.get();
            if (lw != null) {
                try { lw.close(); } catch (Exception ignored) {}
            }
        };
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());

        logStreamExecutor.execute(() -> {
            LogWatch lw = null;
            try {
                lw = k8sClientFacade.openLogWatch(namespace, podName, containerName, tailLines);
                logWatchRef.set(lw);
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(lw.getOutput(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        emitter.send(SseEmitter.event().data(line));
                    }
                }
                emitter.complete();
            } catch (Exception e) {
                // 客户端断连会抛 ClientAbortException，属正常流程，仅非连接中断时记录
                String msg = e.getMessage();
                if (msg == null || (!msg.contains("Broken pipe") && !msg.contains("Connection reset"))) {
                    log.warn("[LogStream] 日志流异常: {}/{}", namespace, podName, e);
                }
                try { emitter.completeWithError(e); } catch (Exception ignored) {}
                if (lw != null) {
                    try { lw.close(); } catch (Exception ignored) {}
                }
            }
        });

        return emitter;
    }
}
