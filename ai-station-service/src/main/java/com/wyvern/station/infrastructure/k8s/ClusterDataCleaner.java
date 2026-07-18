package com.wyvern.station.infrastructure.k8s;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 功能说明：删除集群时级联清理该集群下的全部业务数据
 *
 * <p>实现采用"数据驱动"：直接遍历 {@link ClusterScope#SCOPED_TABLES} 清单，对每张表下发一条
 * {@code DELETE FROM {table} WHERE cluster_id = ?} 语句。这样做的好处是：</p>
 *
 * <ul>
 *   <li>未来新增受 cluster_id 隔离的业务表，只要更新 {@link ClusterScope#SCOPED_TABLES} 常量
 *       即可自动纳入清理，无需改本类；</li>
 *   <li>直接使用 {@link JdbcTemplate} 走原生 JDBC，不会触发 MyBatis-Plus 的
 *       {@code TenantLineInnerInterceptor}，即使删除的是非活跃集群也能精确命中目标行；</li>
 *   <li>表名只从代码内 {@link ClusterScope#SCOPED_TABLES}（final Set）读取，
 *       不接受外部输入，无 SQL 注入风险。</li>
 * </ul>
 *
 * <p>调用方：{@link com.wyvern.station.app.service.impl.K8sClusterServiceImpl#deleteCluster(Long)}，
 * 必须在 {@code @Transactional} 方法内调用，保证级联删除与集群行删除要么全部提交、要么整体回滚。</p>
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 2.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClusterDataCleaner {

    private final JdbcTemplate jdbcTemplate;

    /**
     * 功能说明：级联删除某集群名下的全部业务数据
     *
     * @param clusterId 被删除集群的主键，不可为空
     * @return 受影响的业务行总数（便于审计与日志）
     */
    public int cleanByClusterId(Long clusterId) {
        if (clusterId == null) {
            throw new IllegalArgumentException("clusterId 不能为空");
        }
        Map<String, Integer> perTable = new LinkedHashMap<>();
        int total = 0;
        for (String table : ClusterScope.SCOPED_TABLES) {
            String sql = "DELETE FROM " + table + " WHERE " + ClusterScope.CLUSTER_ID_COLUMN + " = ?";
            int rows = jdbcTemplate.update(sql, clusterId);
            perTable.put(table, rows);
            total += rows;
        }
        log.info("[Cluster] 级联清理 clusterId={} 下的业务数据，共 {} 行，明细={}", clusterId, total, perTable);
        return total;
    }
}
