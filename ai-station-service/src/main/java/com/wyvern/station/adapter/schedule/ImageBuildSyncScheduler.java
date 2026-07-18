package com.wyvern.station.adapter.schedule;

import com.wyvern.station.app.service.BuildRunService;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 功能说明：构建运行记录与集群状态的定时同步入口。
 * <p>按配置间隔（默认 15000ms）触发，未连接 K8s 时跳过。</p>
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 2.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImageBuildSyncScheduler {

    private final BuildRunService buildRunService;
    private final K8sClientHolder k8sClientHolder;

    @Scheduled(fixedDelayString = "${image-build.sync-interval-ms:15000}")
    public void sync() {
        if (!k8sClientHolder.isConnected()) {
            return;
        }
        try {
            buildRunService.syncRunningRuns();
        } catch (Exception e) {
            log.warn("[BuildRun] 定时同步失败: {}", e.getMessage());
        }
    }
}
