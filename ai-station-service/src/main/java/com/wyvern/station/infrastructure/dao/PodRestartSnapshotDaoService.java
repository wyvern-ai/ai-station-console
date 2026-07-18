package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.infrastructure.dao.entity.PodRestartSnapshotEntity;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 功能说明：Pod 重启快照 DAO 服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface PodRestartSnapshotDaoService {

    /**
     * 功能说明：保存一条 Pod 重启快照记录
     *
     * @param podName      Pod 名称
     * @param namespace    命名空间
     * @param restartCount 当前累计重启次数
     */
    void saveSnapshot(String podName, String namespace, int restartCount);

    /**
     * 功能说明：批量保存 Pod 重启快照（一次 DB 交互，替代逐条 INSERT）
     *
     * @param items 快照实体列表，不可为空
     */
    void saveSnapshotBatch(List<PodRestartSnapshotEntity> items);

    /**
     * 功能说明：查询指定 Pod 在时间窗口起始点（sinceTime）之后最早的一条快照
     * <p>用于计算：当前计数 - 窗口起始快照计数 = 窗口内增量重启次数</p>
     *
     * @param podName   Pod 名称
     * @param namespace 命名空间
     * @param sinceTime 窗口起始时间（含）
     * @return 最早快照，若无快照则返回 empty
     */
    Optional<PodRestartSnapshotEntity> findOldestInWindow(String podName, String namespace, Date sinceTime);

    /**
     * 功能说明：批量查询指定命名空间内所有 Pod 在时间窗口内最早的快照（单次 DB 查询）
     * <p>用于 RESTART_LIMIT 告警评估时，避免对每个 Pod 单独发起查询（N+1 问题）</p>
     *
     * @param namespace 命名空间
     * @param sinceTime 窗口起始时间（含）
     * @return podName → 该 Pod 在窗口内最早快照的映射
     */
    Map<String, PodRestartSnapshotEntity> findOldestPerPodInWindow(String namespace, Date sinceTime);

    /**
     * 功能说明：删除 cutoff 时间之前的所有快照，防止表无限增长
     *
     * @param cutoff 保留截止时间，此时间之前的记录全部删除
     */
    void pruneOlderThan(Date cutoff);
}
