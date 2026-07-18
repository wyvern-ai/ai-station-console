package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：操作审计日志——操作对象类型枚举
 *
 * <p>数据库存储英文 {@code code}，前端通过后端接口获取 {@code displayName} 展示中文。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum AuditTargetTypeEnum {

    /**
     * 常驻服务部署实例
     */
    DEPLOYMENT("Deployment", "服务部署"),

    /**
     * Job 任务定义
     */
    JOB_TASK("JobTask", "Job 任务"),

    /**
     * 应用模板
     */
    APP_TEMPLATE("AppTemplate", "应用模板"),

    /**
     * 告警规则
     */
    ALERT_RULE("AlertRule", "告警规则"),

    /**
     * 告警事件
     */
    ALERT_EVENT("AlertEvent", "告警事件"),

    /**
     * 系统配置项
     */
    SYSTEM_CONFIG("SystemConfig", "系统配置"),

    /**
     * K3s 集群连接
     */
    K8S_CLUSTER("K8sCluster", "集群连接"),

    /**
     * Kubernetes 命名空间
     */
    NAMESPACE("Namespace", "命名空间"),

    /**
     * ConfigMap 配置字典
     */
    CONFIG_MAP("ConfigMap", "ConfigMap"),

    /**
     * Kubernetes Pod
     */
    POD("Pod", "Pod"),

    /**
     * 其他集群资源（YAML 直接应用）
     */
    CLUSTER_RESOURCE("ClusterResource", "集群资源"),

    /**
     * Harbor 镜像仓凭据
     */
    HARBOR_REGISTRY("HarborRegistry", "Harbor 镜像仓"),

    /**
     * Git 仓库凭据
     */
    GIT_REPOSITORY_CREDENTIAL("GitRepositoryCredential", "Git 仓库"),

    /**
     * SSH 凭据
     */
    SSH_CREDENTIAL("SshCredential", "SSH 凭据"),

    /**
     * 镜像构建流水线
     */
    BUILD_PIPELINE("BuildPipeline", "构建流水线"),

    /**
     * 构建运行记录
     */
    BUILD_RUN("BuildRun", "构建运行"),

    /**
     * Kubernetes StatefulSet
     */
    STATEFUL_SET("StatefulSet", "StatefulSet"),

    /**
     * Kubernetes DaemonSet
     */
    DAEMON_SET("DaemonSet", "DaemonSet"),

    /**
     * Kubernetes ReplicaSet
     */
    REPLICA_SET("ReplicaSet", "ReplicaSet"),

    /**
     * Kubernetes Job
     */
    JOB("Job", "Job"),

    /**
     * Kubernetes CronJob
     */
    CRON_JOB("CronJob", "CronJob");

    /**
     * 存入数据库的英文 code。
     * <p>与 {@link com.wyvern.station.infrastructure.annotation.AuditLog#targetType()} 保持一致。</p>
     */
    private final String code;

    /**
     * 前端展示用中文名称
     */
    private final String displayName;

    /**
     * 功能说明：根据 code 查找枚举，未匹配时返回 {@code null}
     *
     * @param code 英文 code
     * @return 对应枚举，未找到返回 null
     */
    public static AuditTargetTypeEnum fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (AuditTargetTypeEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }

    /**
     * 功能说明：根据 code 获取中文显示名，未匹配时返回原始 code
     *
     * @param code 英文 code
     * @return 中文显示名，未找到时返回 code 本身
     */
    public static String displayNameOf(String code) {
        AuditTargetTypeEnum e = fromCode(code);
        return e != null ? e.displayName : code;
    }
}
