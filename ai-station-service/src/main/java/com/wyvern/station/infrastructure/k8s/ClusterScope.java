package com.wyvern.station.infrastructure.k8s;

import java.util.Set;

/**
 * 功能说明：K8s 多集群数据隔离常量与辅助
 *
 * <p>与 {@link K8sClientHolder} 协作：{@link K8sClientHolder#getActiveClusterId()} 提供活跃集群主键。
 * 本类仅集中维护 "哪些表需要按 cluster_id 隔离" 的清单，供 MyBatis-Plus TenantLineHandler 使用。</p>
 *
 * <p>清单维护原则：
 * <ul>
 *   <li>业务数据若"描述某 K8s 集群的运行态"（Deployment/Job/Pod/告警/构建 Run）必须加入；</li>
 *   <li>跨集群通用的策略、模板、凭据、审计日志不加入；</li>
 *   <li>新增表时请同时更新本常量与迁移脚本。</li>
 * </ul></p>
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
public final class ClusterScope {

    /**
     * 数据库列名。
     * <p>所有受 scope 影响的表使用该列名，便于拦截器统一处理。</p>
     */
    public static final String CLUSTER_ID_COLUMN = "cluster_id";

    /**
     * 离线模式下的哨兵值，永不匹配任何真实集群 id。
     * <p>用于确保 SELECT 返回空集，UPDATE/DELETE 命中 0 行。</p>
     */
    public static final long OFFLINE_SENTINEL = -1L;

    /**
     * 按 cluster_id 隔离的业务表清单。
     */
    public static final Set<String> SCOPED_TABLES = Set.of(
            "deployment_record",
            "job_execution_record",
            "alert_event",
            "pod_restart_snapshot",
            "build_run"
    );

    private ClusterScope() {
    }

    /**
     * 功能说明：判断某表是否需要按 cluster_id 做隔离
     *
     * @param tableName 数据库表名
     * @return true 表示需要 tenant filter
     */
    public static boolean isScoped(String tableName) {
        return tableName != null && SCOPED_TABLES.contains(tableName.toLowerCase());
    }
}
