package com.wyvern.station.common.enumeration;

/**
 * 功能说明：K3s/K8s 连接状态（用于区分未配置、异常与健康连接）
 *
 * @author wyvern
 * @since 2026-03-31
 * @version 1.0
 */
public enum K8sConnectionStateEnum {

    /**
     * 未配置：无 API 地址 / kubeconfig 等连接参数，需在系统设置中填写
     */
    NOT_CONFIGURED,

    /**
     * 连接异常：已配置或曾建立客户端但当前不可用（启动失败、版本探测失败、已断开等）
     */
    ERROR,

    /**
     * 已连接：客户端存在且 API 版本探测成功
     */
    CONNECTED
}
