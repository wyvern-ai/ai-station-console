package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：Kubernetes Pod {@code status.phase} 标准取值，与集群 API 返回字符串一致。
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum K8sPodPhaseEnum {

    /**
     * Pod 已接受、容器未全部就绪。
     */
    PENDING("Pending"),

    /**
     * 至少一个容器仍在运行。
     */
    RUNNING("Running"),

    /**
     * 所有容器成功终止且不会再重启。
     */
    SUCCEEDED("Succeeded"),

    /**
     * 所有容器已终止且至少一个失败。
     */
    FAILED("Failed"),

    /**
     * 通常因与集群通信失败导致。
     */
    UNKNOWN("Unknown");

    private final String phase;

    /**
     * 与集群返回的 phase 字符串是否相同（区分大小写）。
     *
     * @param actual {@link io.fabric8.kubernetes.api.model.PodStatus#getPhase()}
     * @return 非空且与当前枚举 phase 相等时返回 {@code true}
     */
    public boolean matches(String actual) {
        return phase.equals(actual);
    }
}
