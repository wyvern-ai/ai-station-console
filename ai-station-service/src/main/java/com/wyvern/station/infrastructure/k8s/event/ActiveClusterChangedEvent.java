package com.wyvern.station.infrastructure.k8s.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

/**
 * 功能说明：活跃 K8s 集群切换事件
 *
 * <p>由 {@link com.wyvern.station.infrastructure.k8s.K8sClientHolder} 在执行
 * {@code activate} / {@code disconnectActive} / {@code onClusterRemoved} 时发布。
 * WebSocket 端点（Pod Exec、Pod Log）监听此事件以批量关闭仍挂在旧集群上的在途会话，
 * 避免出现"UI 已切换到集群 B，但终端仍在向集群 A 的 Pod 读写"的跨集群串流。</p>
 *
 * <p>SSH WebSocket 端点（直连物理节点，与 K8s 控制面无关）不订阅此事件。</p>
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
@Getter
public class ActiveClusterChangedEvent extends ApplicationEvent {

    /** 切换前的活跃集群 id，null 表示之前处于离线模式 */
    private final Long oldClusterId;

    /** 切换后的活跃集群 id，null 表示断开后进入离线模式 */
    private final Long newClusterId;

    public ActiveClusterChangedEvent(Object source, Long oldClusterId, Long newClusterId) {
        super(source);
        this.oldClusterId = oldClusterId;
        this.newClusterId = newClusterId;
    }
}
