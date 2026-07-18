package com.wyvern.station.adapter.schedule;

import com.wyvern.station.app.service.AlertEvaluatorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 功能说明：告警触发定时调度器
 * <p>定期调用告警评估引擎，检测 K8s 集群状态并自动触发/恢复告警事件</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertTriggerScheduler {

    private final AlertEvaluatorService alertEvaluatorService;

    /**
     * 功能说明：定期执行告警规则评估，间隔由 alert.eval-interval-ms 配置（默认 60000 ms = 60 秒）
     */
    @Scheduled(fixedDelayString = "${alert.eval-interval-ms:60000}")
    public void triggerEvaluation() {
        log.debug("[AlertScheduler] 开始执行告警规则评估");
        try {
            alertEvaluatorService.evaluate();
        } catch (Exception e) {
            log.error("[AlertScheduler] 告警评估异常", e);
        }
    }
}
