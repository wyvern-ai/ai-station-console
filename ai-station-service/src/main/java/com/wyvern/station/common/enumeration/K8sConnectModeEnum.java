package com.wyvern.station.common.enumeration;

import org.springframework.util.StringUtils;

/**
 * 功能说明：K8s 集群连接方式枚举，与 {@code k8s_cluster.connect_mode} 列、
 * {@code ClusterUpsertRequest.connectMode} 字段取值严格一致
 *
 * <p>持久化与 VO 保持字符串 {@code connectMode}（参考 {@link GitAuthTypeEnum} 的同类设计），
 * 便于前后端在未来新增连接方式时解耦；服务端所有业务分支判断统一走本枚举，
 * 避免魔法值散落在多层。</p>
 *
 * <p>取值：</p>
 * <ul>
 *   <li>{@link #KUBECONFIG} - 粘贴完整 kubeconfig YAML 文本，由后端解析。</li>
 *   <li>{@link #MANUAL}     - 手工填写 masterUrl + token + trustCerts。</li>
 * </ul>
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
public enum K8sConnectModeEnum {

    /**
     * KUBECONFIG：粘贴完整 kubeconfig YAML 文本由后端解析
     */
    KUBECONFIG,

    /**
     * MANUAL：手工填写 masterUrl + token + trustCerts
     */
    MANUAL;

    /**
     * 功能说明：把外部传入的字符串解析为枚举常量，大小写不敏感
     *
     * <p>严格解析：空值/无法识别时抛 {@link IllegalArgumentException}。
     * 请求校验层已用 {@code @Pattern} 做第一道拦截，
     * 此方法在服务端二次使用时遇到异常通常意味着上游校验被绕过，应尽早暴露而非静默回退。</p>
     *
     * @param raw 原始串，例如 {@code "KUBECONFIG"} / {@code "manual"}
     * @return 对应枚举常量
     * @throws IllegalArgumentException 空值或不在白名单时
     */
    public static K8sConnectModeEnum from(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new IllegalArgumentException("connectMode 不能为空");
        }
        String u = raw.trim().toUpperCase();
        for (K8sConnectModeEnum e : values()) {
            if (e.name().equals(u)) {
                return e;
            }
        }
        throw new IllegalArgumentException("不支持的 connectMode: " + raw);
    }

    /**
     * 功能说明：判断外部字符串是否匹配当前枚举（大小写不敏感）
     *
     * <p>与 {@link #from(String)} 相比，本方法对空值/异常值返回 {@code false} 而非抛异常，
     * 适合在 {@code if} 分支里直接使用，不需要先做空判断。</p>
     *
     * @param raw 外部字符串，可空
     * @return {@code true} 匹配当前枚举
     */
    public boolean matches(String raw) {
        return StringUtils.hasText(raw) && this.name().equalsIgnoreCase(raw.trim());
    }
}
