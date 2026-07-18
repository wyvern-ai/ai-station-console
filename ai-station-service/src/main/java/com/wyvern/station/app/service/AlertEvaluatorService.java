package com.wyvern.station.app.service;

/**
 * 功能说明：告警规则评估服务接口
 * <p>定期从 K8s 拉取资源状态，对比启用的告警规则，自动触发和恢复告警事件</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface AlertEvaluatorService {

    /**
     * 功能说明：执行一轮告警规则评估
     * <p>遍历所有启用规则，检查对应的 K8s 资源状态：<br>
     * - 条件成立且无 firing 事件 → 创建新 firing 事件<br>
     * - 存在 firing 事件但条件不再成立 → 自动 resolve</p>
     */
    void evaluate();
}
